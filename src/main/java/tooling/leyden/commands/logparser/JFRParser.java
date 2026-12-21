package tooling.leyden.commands.logparser;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

import jdk.jfr.consumer.RecordedFrame;
import jdk.jfr.consumer.RecordedMethod;
import jdk.jfr.consumer.RecordedStackTrace;
import jdk.jfr.consumer.RecordingFile;
import org.jline.utils.AttributedString;
import org.jline.utils.AttributedStyle;
import tooling.leyden.QuarkusPicocliLineApp;
import tooling.leyden.StatusMessage;
import tooling.leyden.aotcache.Element;
import tooling.leyden.aotcache.ElementFactory;
import tooling.leyden.aotcache.Information;
import tooling.leyden.aotcache.MethodObject;
import tooling.leyden.commands.LoadFileCommand;

/**
 * Parses a JFR recording and detects when each method is observed for the first time.
 *
 * JFR doesn't record every invocation, so a method is considered "called" the first time it shows up either as the
 * traced method of a {@code jdk.MethodTrace} event or in any frame of the stack trace of any event (for example
 * {@code jdk.ExecutionSample}). The first call is the earliest start time found, regardless of the order in which the
 * events are stored in the file.
 */
public class JFRParser extends Parser {

    private static final String METHOD_TRACE_EVENT = "jdk.MethodTrace";

    private final Map<String, Instant> methodsCalled = new HashMap<>();
    private String currentFile = "";

    public JFRParser(LoadFileCommand loadFile, String playground) {
        super(loadFile, playground);
    }

    @Override
    public void actualAccept(String s) {
        throw new UnsupportedOperationException("JFR files are binary. Use parse(Path, BooleanSupplier) instead.");
    }

    @Override
    String getSource() {
        return "Called according to JFR file " + currentFile;
    }

    /**
     * Reads all the events of a recording and keeps, for every method, the earliest moment it was observed.
     */
    public void parse(Path path, BooleanSupplier keepRunning) throws IOException {
        currentFile = path.getFileName().toString();
        try (RecordingFile recording = new RecordingFile(path)) {
            while (recording.hasMoreEvents() && keepRunning.getAsBoolean()) {
                var event = recording.readEvent();
                final Instant when = event.getStartTime();

                if (METHOD_TRACE_EVENT.equals(event.getEventType().getName())
                        && event.getValue("method") instanceof RecordedMethod traced) {
                    register(traced, when);
                }

                //Make sure all the methods in the stack are added
                RecordedStackTrace stackTrace = event.getStackTrace();
                if (stackTrace != null) {
                    for (RecordedFrame frame : stackTrace.getFrames()) {
                        register(frame.getMethod(), when);
                    }
                }
            }
        }
    }

    /**
     * @return The first moment each method was observed, indexed by method key
     * (for example, {@code int java.lang.Math.floorMod(int, int)}).
     */
    public Map<String, Instant> getMethodsCalled() {
        return Collections.unmodifiableMap(methodsCalled);
    }

    private void register(RecordedMethod method, Instant when) {
        if (method == null || method.getType() == null) {
            return;
        }
        methodsCalled.merge(getIdentifier(method.getType().getName(), method.getName(), method.getDescriptor()), when,
                (old, now) -> old == null || (now != null && now.isBefore(old)) ? now : old);
    }

    /**
     * Builds the same key the AOT map uses for methods: {@code returnType package.Class.name(paramType, paramType)}
     */
    static String getIdentifier(String className, String methodName, String descriptor) {
        final List<String> parameters = new ArrayList<>();
        final int end = descriptor.indexOf(')');
        int i = 1;
        while (i < end) {
            i = readType(descriptor, i, parameters);
        }
        final List<String> returnType = new ArrayList<>();
        readType(descriptor, end + 1, returnType);

        return returnType.get(0) + " " + className + "." + methodName + "(" + String.join(", ", parameters) + ")";
    }

    private static int readType(String descriptor, int start, List<String> out) {
        int i = start;
        int dimensions = 0;
        while (descriptor.charAt(i) == '[') {
            dimensions++;
            i++;
        }
        String name;
        switch (descriptor.charAt(i)) {
            case 'B' -> name = "byte";
            case 'C' -> name = "char";
            case 'D' -> name = "double";
            case 'F' -> name = "float";
            case 'I' -> name = "int";
            case 'J' -> name = "long";
            case 'S' -> name = "short";
            case 'Z' -> name = "boolean";
            case 'V' -> name = "void";
            case 'L' -> {
                int semicolon = descriptor.indexOf(';', i);
                name = descriptor.substring(i + 1, semicolon).replace('/', '.');
                i = semicolon;
            }
            default -> {
                name = String.valueOf(descriptor.charAt(i));
                QuarkusPicocliLineApp.addStatusMessage(new StatusMessage(System.currentTimeMillis(),
                        new AttributedString("ERROR: processing JFR method '" + descriptor + "'. ",
                                AttributedStyle.DEFAULT.foreground(AttributedStyle.RED).bold())));
            }
        }
        out.add(name + "[]".repeat(dimensions));
        return i + 1;
    }



    @Override
    public void actualPostProcessing() {
        //Now we update the methods we have found to be called
        for (Map.Entry<String, Instant> entry : methodsCalled.entrySet()) {
            MethodObject method = (MethodObject) ElementFactory.getOrCreate(entry.getKey(), "Method", null, getPlayground());
            method.setCalledDuringProduction(true);
            method.getClassObject().setLoaded(Element.WhichRun.Production);
            method.setLoaded(Element.WhichRun.Production);
            method.addSource(getSource());
            Information.getMyself().updateElement(method);
        }
    }

}
