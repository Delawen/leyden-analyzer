package tooling.leyden.commands;

import java.text.NumberFormat;
import java.util.*;
import java.util.concurrent.Future;
import java.util.stream.Stream;

import org.jline.utils.AttributedString;
import org.jline.utils.AttributedStringBuilder;
import org.jline.utils.AttributedStyle;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import tooling.leyden.aotcache.*;
import tooling.leyden.commands.autocomplete.InfoCommandTypes;
import tooling.leyden.commands.autocomplete.WhichRun;

@Command(name = "info", mixinStandardHelpOptions = true, version = "1.0", description = {
        "Show information and statistics on the AOT Cache based on the information we have loaded." }, subcommands = {
                CommandLine.HelpCommand.class })
class InfoCommand extends BaseCommand {

    @CommandLine.ParentCommand
    DefaultCommand parent;

    @CommandLine.Option(names = { "--type",
            "-t" }, arity = "0..*", description = "What type of statistics we want to show. By default, Summary.", defaultValue = "Summary", completionCandidates = InfoCommandTypes.class)
    protected String[] whatToShow;

    @CommandLine.Option(names = {
            "-v" }, arity = "0..1", description = "Display inline information about each element.", defaultValue = "false")
    protected Boolean verbose;

    @CommandLine.Option(names = {
            "-hints" }, arity = "0..1", description = "Display hints on how to explore further.", defaultValue = "false")
    protected Boolean hints;

    private final NumberFormat intFormat = NumberFormat.getIntegerInstance();
    private final AttributedStyle greenFormat = AttributedStyle.DEFAULT.bold().foreground(AttributedStyle.GREEN);
    private final AttributedStyle blueFormat = AttributedStyle.DEFAULT.bold().foreground(AttributedStyle.BLUE);
    private final AttributedStyle redFormat = AttributedStyle.DEFAULT.bold().foreground(AttributedStyle.RED);
    private final AttributedStyle infoFormat = AttributedStyle.DEFAULT.foreground(AttributedStyle.BRIGHT);
    private final AttributedStyle tipFormat = AttributedStyle.DEFAULT.foreground(AttributedStyle.YELLOW);

    public void execution() {
        if (shouldShow(InfoCommandTypes.Types.Summary.name())) {
            printSummary().println(parent.getTerminal());
        }
        if (shouldShow(InfoCommandTypes.Types.Count.name())) {
            count().println(parent.getTerminal());
        }
    }

    private boolean shouldShow(String s) {
        return this.whatToShow.length == 0
                || Arrays.asList(this.whatToShow).contains(s);
    }

    public AttributedString count() {
        AttributedStringBuilder str = new AttributedStringBuilder();
        Map<String, Long> counts = parent.getInformation().getDetailedCount(Information.getMyself().getPlaygroundObject());
        counts.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(entry -> str.append(String.format("%1$25s", entry.getKey()) + " => " + entry.getValue()));
        return str.toAttributedString();
    }

    protected AttributedString printSummary() {

        AttributedStringBuilder str = new AttributedStringBuilder();
        //Some formatting output utilities
        final var percentFormat = NumberFormat.getPercentInstance();
        percentFormat.setMaximumFractionDigits(2);
        percentFormat.setMinimumFractionDigits(2);

        CommonParameters params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setLoaded(WhichRun.production);
        params.setTypes(new String[] { "Class" });
        Playground playground = Information.getMyself().getPlaygroundObject();
        var futureClassCachedAndUsed = parent.getInformation().getFutureCount(params, playground);

        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setLoaded(WhichRun.both);
        params.setTypes(new String[] { "Class" });
        var futureClassCachedAndUsed2 = parent.getInformation().getFutureCount(params, playground);

        params = new CommonParameters();
        params.setTypes(new String[] { "Class" });
        params.setLoaded(WhichRun.production);
        params.setUse(CommonParameters.ElementsToUse.notCached);
        var futureClassesNotCachedAndUsed = parent.getInformation().getFutureCount(params, playground);

        params = new CommonParameters();
        params.setTypes(new String[] { "Class" });
        params.setLoaded(WhichRun.training);
        params.setUse(CommonParameters.ElementsToUse.cached);
        var futureClassesCachedAndNotUsed = parent.getInformation().getFutureCount(params, playground);

        params = new CommonParameters();
        params.setTypes(new String[] { "Class" });
        params.setLoaded(WhichRun.production);
        params.setUse(CommonParameters.ElementsToUse.notCached);
        params.setLambdas(false);
        var futureExtLambdas = parent.getInformation().getFutureCount(params, playground);

        params = new CommonParameters();
        params.setTypes(new String[] { "Class" });
        params.setLoaded(WhichRun.production);
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setLambdas(false);
        var futureLambdas = parent.getInformation().getFutureCount(params, playground);

        params = new CommonParameters();
        params.setTypes(new String[] { "Class" });
        params.setLoaded(WhichRun.both);
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setLambdas(false);
        var futureLambdas2 = parent.getInformation().getFutureCount(params, playground);

        params = new CommonParameters();
        params.setLoaded(WhichRun.training);
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "Class" });
        var futureClassesCachedNotUsed = parent.getInformation().getFutureCount(params, playground);

        params = new CommonParameters();
        params.setTypes(new String[] { "Object" });
        params.setUse(CommonParameters.ElementsToUse.cached);
        var futureObjectCount = parent.getInformation().getFutureCount(params, playground);

        params = new CommonParameters();
        params.setTypes(new String[] { "Object" });
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setShowAOTInited(true);
        var futureAotInited = parent.getInformation().getFutureCount(params, playground);

        params = new CommonParameters();
        params.setTypes(new String[] { "Object" });
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setShowAOTInited(null);
        params.setInstanceOf("java.lang.Class");
        var futureClassInstances = parent.getInformation().getFutureCount(params, playground);

        params = new CommonParameters();
        params.setTypes(new String[] { "Object" });
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setShowAOTInited(null);
        params.setInstanceOf("java.lang.String");
        var futureStringInstances = parent.getInformation().getFutureCount(params, playground);

        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "KlassTrainingData" });
        var futureKlassTrainingData = parent.getInformation().getFutureCount(params, playground);

        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "MethodCounters" });
        var futureMethodCounters = parent.getInformation().getFutureCount(params, playground);

        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "MethodData" });
        var futureMethodData = parent.getInformation().getFutureCount(params, playground);

        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "MethodTrainingData" });
        var futureMethodTrainingData = parent.getInformation().getFutureCount(params, playground);

        //code cache
        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "NMethod" });
        var futureNMethod = parent.getInformation().getFutureElements(params);
        var futureNMethodCount = parent.getInformation().getFutureCount(params, playground);

        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "StubGenBlob" });
        var futureStubGenBlob = parent.getInformation().getFutureCount(params, playground);

        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "SharedBlob" });
        var futureSharedBlob = parent.getInformation().getFutureCount(params, playground);

        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "Adapter" });
        var futureAdapter = parent.getInformation().getFutureCount(params, playground);

        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "C1Blob" });
        var futureC1Blob = parent.getInformation().getFutureCount(params, playground);

        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "C2Blob" });
        var futureC2Blob = parent.getInformation().getFutureCount(params, playground);

        double methodsSize = parent.getInformation().getMethodsCount(null, null, null, CommonParameters.ElementsToUse.cached);

        str.append(printSectionTitle("Production Run"));
        printVerboseInfo(str, "This section reflects how the production run performed.");
        double classesCachedAndUsed = getFutureDouble(futureClassCachedAndUsed) + getFutureDouble(futureClassCachedAndUsed2);
        double classesNotCachedAndUsed = getFutureDouble(futureClassesNotCachedAndUsed);
        double classesCachedAndNotUsed = getFutureDouble(futureClassesCachedAndNotUsed);
        double classesCached = classesCachedAndUsed + classesCachedAndNotUsed;
        if (classesNotCachedAndUsed + classesCachedAndUsed <= 0) {
            str.append(new AttributedString("Production run information is missing.", redFormat));
            str.append(AttributedString.NEWLINE);
            printVerboseTip(str, "Please, load a log that represents a production run using the AOT Cache.");
            printVerboseTip(str, "To create the log, you should at least use the following tags: " +
                    "-Xlog:class+load=info,aot+resolve*=trace,aot+codecache+exit=debug,aot=warning:file=./.....aot.log:level,tags");
        } else {
            str.append(subSectionTitle("Classes"));
            printVerboseInfo(str, "Classes loaded and used during production run.");
            var prefix = "    ";
            printPercentage(str, prefix, "Cached", classesCachedAndUsed + classesNotCachedAndUsed, percentFormat,
                    greenFormat, classesCachedAndUsed, " of classes used");
            printVerboseInfo(str, "Cached classes are the ones that were loaded from the AOT Cache. " +
                    "The higher the percentage here, the better.");
            printPercentage(str, prefix, "Not Cached", classesCachedAndUsed + classesNotCachedAndUsed, percentFormat,
                    redFormat, classesNotCachedAndUsed, " of classes used");
            printVerboseInfo(str, "Classes that were used during production that were not loaded from the AOT Cache. ");
            printVerboseTip(str, "You can find them with the command 'ls --loaded=production --use=notCached'. ");

            var lambdasCached = classesCachedAndUsed - (getFutureDouble(futureLambdas) + getFutureDouble(futureLambdas2));
            var lambdasNotCached = classesNotCachedAndUsed - getFutureDouble(futureExtLambdas);
            str.append(subSectionTitle("Lambda Methods"));
            printVerboseInfo(str, "How many lambda methods your production run used.");
            printVerboseInfo(str, "Each lambda method is represented on the JVM with an inner class.");
            printPercentage(str, prefix, "Cached", lambdasCached + lambdasNotCached, percentFormat, greenFormat, lambdasCached, " of total lambdas");
            printVerboseInfo(str, "Cached lambda methods are the ones that were loaded from the AOT Cache. " +
                    "The higher the percentage here, the better.");
            printPercentage(str, prefix, "Not Cached", lambdasCached + lambdasNotCached, percentFormat, redFormat, lambdasNotCached, " of total lambdas");
            printVerboseInfo(str, "Lambda methods used in production but not cached. Sometimes there are issues storing " +
                    "specific classes and methods. Check for warnings with the warning command.");
        }

        str.append(printSectionTitle("AOT Cache"));
        printVerboseInfo(str, "Information on this section reflects what is inside the AOT Cache and how did the training " +
                "run perform.");

        if (classesNotCachedAndUsed + classesCachedAndUsed + classesCachedAndNotUsed <= 0) {
            str.append(new AttributedString("Classes information is missing.", redFormat));
            str.append(AttributedString.NEWLINE);
            printVerboseTip(
                    str, "Please, load an aot map file generated with -Xlog:aot+map=trace,aot+map+oops=trace:file=[...]aot.map:none:filesize=0 .");
        } else {
            str.append(subSectionTitle("Metadata"));
            var prefix = "    ";
            printVerboseInfo(
                    str, "This is the information derived from the bytecode about classes, methods, and their relationships.");
            printVerboseInfo(str, "It could be those classes and methods were used, or just referenced from, during training run.");
            str.append(new AttributedString(prefix + " > Classes: ", AttributedStyle.DEFAULT));
            str.append(new AttributedString(intFormat.format(classesCached), greenFormat));
            str.append(AttributedString.NEWLINE);
            printVerboseInfo(str, "These are classes that were loaded during training run and stored on the AOT cache.");
            printVerboseTip(str, "You can find them with the command 'ls --use=cached -t=Class'. ");
            printPercentage(str, prefix + "  ", "Cached and not used", classesCached,
                    percentFormat, redFormat, classesCachedAndNotUsed, " of total classes cached");
            printVerboseInfo(str, "These are classes that were used during training and stored on the AOT cache, but " +
                    "the production run didn't use them. They probably shouldn't have been stored. Check your " +
                    "training and look for testing classes or classes that don't belong to production configuration.");
            printVerboseTip(str, "You can find them with the command 'ls --loaded=training --use=cached'. ");
            printPercentage(str, prefix + "  ", "KlassTrainingData", classesCached,
                    percentFormat, greenFormat, getFutureDouble(futureKlassTrainingData), " of total classes cached");
            printVerboseInfo(str, "This reflects how many classes have been trained.");

            var methodCounters = getFutureDouble(futureMethodCounters);
            str.append(new AttributedString(prefix + " > Methods: ", AttributedStyle.DEFAULT));
            str.append(new AttributedString(intFormat.format(methodsSize), greenFormat));
            str.append(AttributedString.NEWLINE);
            printVerboseInfo(str, "Methods whose metadata has been stored on the Cache.");
            prefix = "      ";
            printPercentage(str, prefix, "MethodCounters", methodsSize, percentFormat, greenFormat,
                    methodCounters, " of total methods cached");
            printVerboseInfo(str, "How many of those methods were run a significant amount of times.");
            printPercentage(str, prefix, "MethodData", methodsSize, percentFormat, greenFormat,
                    getFutureDouble(futureMethodData), " of total methods cached");
            printPercentage(str, prefix, "MethodTrainingData", methodsSize, percentFormat, greenFormat,
                    getFutureDouble(futureMethodTrainingData), " of total methods cached");
            printVerboseInfo(str, "MethodData and MethodTrainingData shows how many of those methods were profiled " +
                    "and to what extent.");


            str.append(subSectionTitle("Objects"));
            str.append(AttributedString.NEWLINE);
            prefix = "    ";
            str.append(new AttributedString(prefix + " -> Total: ", AttributedStyle.DEFAULT));
            var objectCount = getFutureDouble(futureObjectCount);
            str.append(new AttributedString(intFormat.format(objectCount), greenFormat));
            str.append(AttributedString.NEWLINE);
            printVerboseInfo(str, "Objects are instances from classes that we were able to store on the AOT Cache.");
            printVerboseTip(str, "You can find them with the command 'ls -t=Object'. ");
            if (objectCount > 0) {
                printPercentage(str, prefix, "AOT-inited", objectCount, percentFormat, greenFormat,
                        getFutureDouble(futureAotInited), " of total objects cached");
                printVerboseInfo(str, "Instances that are already cl-inited, like setting up static fields.");
                printVerboseTip(str, "You can find them with the command 'ls --showAOTInited=true -t=Object'. ");
                printPercentage(str, prefix, "java.lang.Class instances", objectCount, percentFormat, greenFormat,
                        getFutureDouble(futureClassInstances), " of total objects cached");
                printVerboseTip(str, "You can find them with the command 'ls --instanceOf=java.lang.Class'. ");
                printPercentage(str, prefix, "java.lang.String instances", objectCount, percentFormat, greenFormat,
                        getFutureDouble(futureStringInstances), " of total objects cached");
                printVerboseTip(str, "You can find them with the command 'ls --instanceOf=java.lang.String'. ");
            }
        }

        Map<Integer, Long> trainingCompilationLevels = parent.getInformation().getCompiledTrainingLevelsForCachedMethods();

        str.append(subSectionTitle("CompileTrainingData"));
        var prefix = "    ";
        printVerboseInfo(str, "Information to compile methods to different levels/tiers of compilation.");
        for (Integer level : trainingCompilationLevels.keySet().stream().sorted().toList()) {
            printPercentage(str, prefix, "Tier " + level, methodsSize, percentFormat,
                    greenFormat, Double.valueOf(trainingCompilationLevels.get(level)), "");
        }
        printVerboseInfo(str, "The same method could store information to compile on more than one level. " +
                "Percentages reflect the percentage of methods compiled to this level.");
        printVerboseTip(str, "You can find compilation levels of any method with the command " +
                "'describe -t=Method -i=\"void com.example.Class.method(com.example.Argument, com.example.Argument2)\"'.");


        Double nmethods = getFutureDouble(futureNMethodCount);
        printVerboseInfo(str, "Summarized information of what is inside the Code Cache.");
        printVerboseTip(str, "This section is only available on newer versions of the JDK.");
        if (nmethods > 0) {
            Map<Integer, Integer> compilationLevels = new HashMap<>();
            getFutureElementStream(futureNMethod).forEach(e -> {
                int compilationLevel = ((NMethodObject) e).getCompilationLevel();
                compilationLevels.putIfAbsent(compilationLevel, 0);
                compilationLevels.replace(compilationLevel, compilationLevels.get(compilationLevel) + 1);
            });
            str.append(printSectionTitle("Code Cache"));
            prefix = "  ";
            str.append(new AttributedString(prefix + "> Adapters: ", AttributedStyle.DEFAULT));
            str.append(new AttributedString("" + getFutureLong(futureAdapter), greenFormat));
            str.append(AttributedString.NEWLINE);
            str.append(new AttributedString(prefix + "> StubGenBlob: ", AttributedStyle.DEFAULT));
            str.append(new AttributedString("" + getFutureLong(futureStubGenBlob), greenFormat));
            str.append(AttributedString.NEWLINE);
            str.append(new AttributedString(prefix + "> SharedBlob: ", AttributedStyle.DEFAULT));
            str.append(new AttributedString("" + getFutureLong(futureSharedBlob), greenFormat));
            str.append(AttributedString.NEWLINE);
            str.append(new AttributedString(prefix + "> C1Blob: ", AttributedStyle.DEFAULT));
            str.append(new AttributedString("" + getFutureLong(futureC1Blob), greenFormat));
            str.append(AttributedString.NEWLINE);
            str.append(new AttributedString(prefix + "> C2Blob: ", AttributedStyle.DEFAULT));
            str.append(new AttributedString("" + getFutureLong(futureC2Blob), greenFormat));
            str.append(AttributedString.NEWLINE);

            double methodsWithNMethods = parent.getInformation()
                    .getMethodsCount(true,  null, null, CommonParameters.ElementsToUse.cached);

            params = new CommonParameters();
            params.setUse(CommonParameters.ElementsToUse.cached);
            params.setExcludePackageName(new String[] {"sun", "java", "jdk"});
            double methodsWithNMethodsNotFromJVM = parent.getInformation()
                    .getMethodsCount(params, null, null, true, playground);
            params = new CommonParameters();
            params.setUse(CommonParameters.ElementsToUse.cached);
            params.setLoaded(WhichRun.production);
            params.setExcludePackageName(new String[] {"sun", "java", "jdk"});
            double methodsWithNMethodsUsed = parent.getInformation()
                    .getMethodsCount(params, null, null, true, playground);
            str.append(subSectionTitle("Methods"));
            printVerboseTip(str, "You can explore more about methods with the command 'method'.");
            printPercentage(str, prefix, "Methods without NMethods", methodsSize, percentFormat,
                    redFormat, methodsSize - methodsWithNMethods , " of total cached methods");
            printVerboseInfo(str, "These are methods that were hot enough during training to be compiled.");
            printPercentage(str, prefix, "Methods with NMethods", methodsSize, percentFormat,
                    greenFormat, methodsWithNMethods , " of total cached methods");
            printVerboseInfo(str, "These are methods that were not hot enough during training to be compiled but are cached anyway.");
            printPercentage(str, prefix + "  ", "Used in production", methodsWithNMethodsNotFromJVM, percentFormat,
                    greenFormat, methodsWithNMethodsUsed, " of total methods not from the JVM with nmethods");
            printPercentage(str, prefix + "  ", "Not used in production", methodsWithNMethodsNotFromJVM, percentFormat,
                    redFormat,methodsWithNMethodsNotFromJVM - methodsWithNMethodsUsed , " of total methods not from the JVM with nmethods");
            str.append(new AttributedString(prefix + "Note that the usage information comes from JFR and may be missing methods called during production.",
                    infoFormat));
            str.append(AttributedString.NEWLINE);
            str.append(new AttributedString(prefix + "Note that the usage information comes from JFR and does not consider JDK classes and methods.",
                    infoFormat));
            str.append(AttributedString.NEWLINE);

            str.append(new AttributedString(prefix + " > NMethods: ", AttributedStyle.DEFAULT));
            str.append(AttributedString.NEWLINE);
            printVerboseInfo(str, "Compiled code stored on the cache");
            prefix = "      ";
            str.append(new AttributedString(prefix + "Total: ", AttributedStyle.DEFAULT));
            str.append(new AttributedString("" + nmethods.intValue(), greenFormat));
            str.append(AttributedString.NEWLINE);
            for (Integer level : compilationLevels.keySet().stream().sorted().toList()) {
                printPercentage(str, prefix, "Tier " + level, nmethods, percentFormat,
                        greenFormat, Double.valueOf(compilationLevels.get(level)), "");
            }

        }

        return str.toAttributedString();
    }

    private static Stream<Element> getFutureElementStream(Future<Stream<Element>> future)  {
        try {
            return future.get();
        } catch (Exception e) {
            return Stream.empty();
        }
    }

    private AttributedString printSectionTitle(String title) {
        AttributedStringBuilder str = new AttributedStringBuilder();
        str.append(new AttributedString(title.toUpperCase(Locale.ROOT) + ":", blueFormat));
        str.append(AttributedString.NEWLINE);
        return str.toAttributedString();
    }

    private AttributedString subSectionTitle(String title) {
        AttributedStringBuilder str = new AttributedStringBuilder();
        str.append(new AttributedString("  > " + title + ":", blueFormat));
        str.append(AttributedString.NEWLINE);
        return str.toAttributedString();
    }

    private static double getFutureDouble(Future<Long> future) {
        try {
            return future.get();
        } catch (Exception e) {
            return -1d;
        }
    }
    private static long getFutureLong(Future<Long> future) {
        try {
            return future.get();
        } catch (Exception e) {
            return -1l;
        }
    }

    private void printVerboseInfo(AttributedStringBuilder str, String info) {
        if (verbose) {
            str.append(new AttributedString("  ℹ\uFE0F   " + info, infoFormat));
            str.append(AttributedString.NEWLINE);
        }
    }

    private void printVerboseTip(AttributedStringBuilder str, String info) {
        if (hints) {
            str.append(new AttributedString("  \uD83D\uDCA1  " + info, tipFormat));
            str.append(AttributedString.NEWLINE);
        }
    }

    private void printPercentage(AttributedStringBuilder str, String prefix, String title, Double total, NumberFormat percentFormat,
                                 AttributedStyle numStyle, Double partial, String explanation) {
        str.append(new AttributedString(prefix + " -> " + title + ": ", AttributedStyle.DEFAULT));
        str.append(new AttributedString(intFormat.format(partial), numStyle));
        str.append(new AttributedString(" (", AttributedStyle.DEFAULT));
        if (partial == 0) {
            str.append(new AttributedString(percentFormat.format(0), numStyle));
        }
        else {
            str.append(new AttributedString(percentFormat.format(partial / total), numStyle));
        }
        str.append(new AttributedString(explanation, AttributedStyle.DEFAULT));
        str.append(new AttributedString(")", AttributedStyle.DEFAULT));
        str.append(AttributedString.NEWLINE);
    }
}
