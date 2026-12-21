package tooling.leyden.commands;

import java.text.NumberFormat;
import java.util.*;
import java.util.concurrent.Future;
import java.util.stream.Stream;

import org.jline.utils.AttributedString;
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
    private String[] whatToShow;

    @CommandLine.Option(names = {
            "-v" }, arity = "0..1", description = "Display inline information about each element.", defaultValue = "false")
    private Boolean verbose;

    @CommandLine.Option(names = {
            "-hints" }, arity = "0..1", description = "Display hints on how to explore further.", defaultValue = "false")
    private Boolean hints;

    private final NumberFormat intFormat = NumberFormat.getIntegerInstance();
    private final AttributedStyle greenFormat = AttributedStyle.DEFAULT.bold().foreground(AttributedStyle.GREEN);
    private final AttributedStyle blueFormat = AttributedStyle.DEFAULT.bold().foreground(AttributedStyle.BLUE);
    private final AttributedStyle redFormat = AttributedStyle.DEFAULT.bold().foreground(AttributedStyle.RED);
    private final AttributedStyle infoFormat = AttributedStyle.DEFAULT.foreground(AttributedStyle.BRIGHT);
    private final AttributedStyle tipFormat = AttributedStyle.DEFAULT.foreground(AttributedStyle.YELLOW);

    public void execution() {
        if (shouldShow(InfoCommandTypes.Types.Configuration.name()))
            print(InfoCommandTypes.Types.Configuration.name(), parent.getInformation().getConfiguration());
        if (shouldShow(InfoCommandTypes.Types.Summary.name())) {
            printSummary();
        }
        if (shouldShow(InfoCommandTypes.Types.Count.name())) {
            count();
        }
    }

    public void count() {
        Map<String, Long> counts = parent.getInformation().getDetailedCount(Information.getMyself().getPlaygroundObject());
        counts.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(entry -> parent.getOut()
                        .println(String.format("%1$25s", entry.getKey()) + " => " + entry.getValue()));
    }

    private boolean shouldShow(String s) {
        return this.whatToShow.length == 0
                || Arrays.asList(this.whatToShow).contains(s);
    }

    private void print(String title, List<Configuration> configuration) {
        parent.getOut().println('\n' + title + ": ");
        parent.getOut().println("  _________");
        for (Configuration config : configuration) {
            parent.getOut().println("  | " + config.getKey() + " -> " + config.getValue());
        }
        parent.getOut().println("  |________");
    }

    private void printSummary() {

        //Some formatting output utilities
        final var percentFormat = NumberFormat.getPercentInstance();
        percentFormat.setMaximumFractionDigits(2);
        percentFormat.setMinimumFractionDigits(2);

        CommonParameters params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setLoaded(WhichRun.production);
        params.setTypes(new String[] { "Class" });
        var futureClassCachedAndUsed = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setLoaded(WhichRun.both);
        params.setTypes(new String[] { "Class" });
        var futureClassCachedAndUsed2 = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        params = new CommonParameters();
        params.setTypes(new String[] { "Class" });
        params.setLoaded(WhichRun.production);
        params.setUse(CommonParameters.ElementsToUse.notCached);
        var futureClassesNotCachedAndUsed = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        params = new CommonParameters();
        params.setTypes(new String[] { "Class" });
        params.setLoaded(WhichRun.training);
        params.setUse(CommonParameters.ElementsToUse.cached);
        var futureClassesCachedAndNotUsed = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        params = new CommonParameters();
        params.setTypes(new String[] { "Class" });
        params.setLoaded(WhichRun.production);
        params.setUse(CommonParameters.ElementsToUse.notCached);
        params.setLambdas(false);
        var futureExtLambdas = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        params = new CommonParameters();
        params.setTypes(new String[] { "Class" });
        params.setLoaded(WhichRun.production);
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setLambdas(false);
        var futureLambdas = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        params = new CommonParameters();
        params.setTypes(new String[] { "Class" });
        params.setLoaded(WhichRun.both);
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setLambdas(false);
        var futureLambdas2 = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        params = new CommonParameters();
        params.setLoaded(WhichRun.training);
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "Class" });
        var futureClassesCachedNotUsed = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        params = new CommonParameters();
        params.setTypes(new String[] { "Object" });
        params.setUse(CommonParameters.ElementsToUse.cached);
        var futureObjectCount = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        params = new CommonParameters();
        params.setTypes(new String[] { "Object" });
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setShowAOTInited(true);
        var futureAotInited = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        params = new CommonParameters();
        params.setTypes(new String[] { "Object" });
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setShowAOTInited(null);
        params.setInstanceOf("java.lang.Class");
        var futureClassInstances = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        params = new CommonParameters();
        params.setTypes(new String[] { "Object" });
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setShowAOTInited(null);
        params.setInstanceOf("java.lang.String");
        var futureStringInstances = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "KlassTrainingData" });
        var futureKlassTrainingData = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "MethodCounters" });
        var futureMethodCounters = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "MethodData" });
        var futureMethodData = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "MethodTrainingData" });
        var futureMethodTrainingData = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        //code cache
        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "NMethod" });
        var futureNMethod = parent.getInformation().getFutureElements(params);
        var futureNMethodCount = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "StubGenBlob" });
        var futureStubGenBlob = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "SharedBlob" });
        var futureSharedBlob = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "Adapter" });
        var futureAdapter = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "C1Blob" });
        var futureC1Blob = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        params = new CommonParameters();
        params.setUse(CommonParameters.ElementsToUse.cached);
        params.setTypes(new String[] { "C2Blob" });
        var futureC2Blob = parent.getInformation().getFutureCount(params, Information.getMyself().getPlaygroundObject());

        double methodsSize = parent.getInformation().getMethodsCount(null, null, null, CommonParameters.ElementsToUse.cached);

        printSectionTitle("Production Run").println(parent.getTerminal());
        printVerboseInfo("This section reflects how the production run performed.");
        double classesCachedAndUsed = getFutureDouble(futureClassCachedAndUsed) + getFutureDouble(futureClassCachedAndUsed2);
        double classesNotCachedAndUsed = getFutureDouble(futureClassesNotCachedAndUsed);
        double classesCachedAndNotUsed = getFutureDouble(futureClassesCachedAndNotUsed);
        double classesCached = classesCachedAndUsed + classesCachedAndNotUsed;
        if (classesNotCachedAndUsed + classesCachedAndUsed <= 0) {
            (new AttributedString(
                    "Production run information is missing.", redFormat)).println(parent.getTerminal());
            printVerboseTip("Please, load a log that represents a production run using the AOT Cache.");
            printVerboseTip("To create the log, you should at least use the following tags: " +
                    "-Xlog:class+load=info,aot+resolve*=trace,aot+codecache+exit=debug,aot=warning:file=./.....aot.log:level,tags");
        } else {
            printSubSectionTitle("Classes").println(parent.getTerminal());
            printVerboseInfo("Classes loaded and used during production run.");
            var prefix = "    ";
            printPercentage(prefix, "Cached", classesCachedAndUsed + classesNotCachedAndUsed, percentFormat,
                    greenFormat, classesCachedAndUsed, " of classes used");
            printVerboseInfo("Cached classes are the ones that were loaded from the AOT Cache. " +
                    "The higher the percentage here, the better.");
            printPercentage(prefix, "Not Cached", classesCachedAndUsed + classesNotCachedAndUsed, percentFormat,
                    redFormat, classesNotCachedAndUsed, " of classes used");
            printVerboseInfo("Classes that were used during production that were not loaded from the AOT Cache. ");
            printVerboseTip("You can find them with the command 'ls --loaded=production --use=notCached'. ");

            var lambdasCached = classesCachedAndUsed - (getFutureDouble(futureLambdas) + getFutureDouble(futureLambdas2));
            var lambdasNotCached = classesNotCachedAndUsed - getFutureDouble(futureExtLambdas);
            printSubSectionTitle("Lambda Methods").println(parent.getTerminal());
            printVerboseInfo("How many lambda methods your production run used.");
            printVerboseInfo("Each lambda method is represented on the JVM with an inner class.");
            printPercentage(prefix, "Cached", lambdasCached + lambdasNotCached, percentFormat, greenFormat, lambdasCached, " of total lambdas");
            printVerboseInfo("Cached lambda methods are the ones that were loaded from the AOT Cache. " +
                    "The higher the percentage here, the better.");
            printPercentage(prefix, "Not Cached", lambdasCached + lambdasNotCached, percentFormat, redFormat, lambdasNotCached, " of total lambdas");
            printVerboseInfo("Lambda methods used in production but not cached. Sometimes there are issues storing " +
                    "specific classes and methods. Check for warnings with the warning command.");
        }

        printSectionTitle("AOT Cache").println(parent.getTerminal());
        printVerboseInfo("Information on this section reflects what is inside the AOT Cache and how did the training " +
                "run perform.");

        if (classesNotCachedAndUsed + classesCachedAndUsed + classesCachedAndNotUsed <= 0) {
            (new AttributedString("Classes information is missing.", redFormat))
                    .println(parent.getTerminal());
            printVerboseTip(
                    "Please, load an aot map file generated with -Xlog:aot+map=trace,aot+map+oops=trace:file=[...]aot.map:none:filesize=0 .");
        } else {
            printSubSectionTitle("Metadata").println(parent.getTerminal());
            var prefix = "    ";
            printVerboseInfo(
                    "This is the information derived from the bytecode about classes, methods, and their relationships.");
            printVerboseInfo("It could be those classes and methods were used, or just referenced from, during training run.");
            (new AttributedString(prefix + " > Classes: ", AttributedStyle.DEFAULT)).print(parent.getTerminal());
            (new AttributedString(intFormat.format(classesCached), greenFormat)).println(parent.getTerminal());
            printVerboseInfo("These are classes that were loaded during training run and stored on the AOT cache.");
            printVerboseTip("You can find them with the command 'ls --use=cached -t=Class'. ");
            printPercentage(prefix + "  ", "Cached and not used", classesCached,
                    percentFormat, redFormat, classesCachedAndNotUsed, " of total classes cached");
            printVerboseInfo("These are classes that were used during training and stored on the AOT cache, but " +
                    "the production run didn't use them. They probably shouldn't have been stored. Check your " +
                    "training and look for testing classes or classes that don't belong to production configuration.");
            printVerboseTip("You can find them with the command 'ls --loaded=training --use=cached'. ");
            printPercentage(prefix + "  ", "KlassTrainingData", classesCached,
                    percentFormat, greenFormat, getFutureDouble(futureKlassTrainingData), " of total classes cached");
            printVerboseInfo("This reflects how many classes have been trained.");

            var methodCounters = getFutureDouble(futureMethodCounters);
            (new AttributedString(prefix + " > Methods: ", AttributedStyle.DEFAULT)).print(parent.getTerminal());
            (new AttributedString(intFormat.format(methodsSize), greenFormat)).println(parent.getTerminal());
            printVerboseInfo("Methods whose metadata has been stored on the Cache.");
            prefix = "      ";
            printPercentage(prefix, "MethodCounters", methodsSize, percentFormat, greenFormat,
                    methodCounters, " of total methods cached");
            printVerboseInfo("How many of those methods were run a significant amount of times.");
            printPercentage(prefix, "MethodData", methodsSize, percentFormat, greenFormat,
                    getFutureDouble(futureMethodData), " of total methods cached");
            printPercentage(prefix, "MethodTrainingData", methodsSize, percentFormat, greenFormat,
                    getFutureDouble(futureMethodTrainingData), " of total methods cached");
            printVerboseInfo("MethodData and MethodTrainingData shows how many of those methods were profiled " +
                    "and to what extent.");


            printSubSectionTitle("Objects").println(parent.getTerminal());
            prefix = "    ";
            (new AttributedString(prefix + " -> Total: ", AttributedStyle.DEFAULT)).print(parent.getTerminal());
            var objectCount = getFutureDouble(futureObjectCount);
            (new AttributedString(intFormat.format(objectCount), greenFormat)).println(parent.getTerminal());
            printVerboseInfo("Objects are instances from classes that we were able to store on the AOT Cache.");
            printVerboseTip("You can find them with the command 'ls -t=Object'. ");
            if (objectCount > 0) {
                printPercentage(prefix, "AOT-inited", objectCount, percentFormat, greenFormat,
                        getFutureDouble(futureAotInited), " of total objects cached");
                printVerboseInfo("Instances that are already cl-inited, like setting up static fields.");
                printVerboseTip("You can find them with the command 'ls --showAOTInited=true -t=Object'. ");
                printPercentage(prefix, "java.lang.Class instances", objectCount, percentFormat, greenFormat,
                        getFutureDouble(futureClassInstances), " of total objects cached");
                printVerboseTip("You can find them with the command 'ls --instanceOf=java.lang.Class'. ");
                printPercentage(prefix, "java.lang.String instances", objectCount, percentFormat, greenFormat,
                        getFutureDouble(futureStringInstances), " of total objects cached");
                printVerboseTip("You can find them with the command 'ls --instanceOf=java.lang.String'. ");
            }
        }


        Map<Integer, Integer> trainingCompilationLevels = new HashMap<>();
        try {
           parent.getInformation()
                   .getMethods(null, null, null, CommonParameters.ElementsToUse.cached)
                   .forEach(method -> {
                io.quarkus.narayana.jta.QuarkusTransaction.joiningExisting().run(() -> {
                    for (Map.Entry<Integer, Element> entry : ((MethodObject)Information.getMyself().refresh(method)).getCompileTrainingDataElements().entrySet()) {
                        trainingCompilationLevels.putIfAbsent(entry.getKey(), 0);
                        trainingCompilationLevels.replace(entry.getKey(), trainingCompilationLevels.get(entry.getKey()) + 1);
                    }
                });
            });
        } catch (Exception e) {
        }

        printSubSectionTitle("CompileTrainingData").println(parent.getTerminal());
        var prefix = "    ";
        printVerboseInfo("Information to compile methods to different levels/tiers of compilation.");
        for (Integer level : trainingCompilationLevels.keySet().stream().sorted().toList()) {
            printPercentage(prefix, "Tier " + level, methodsSize, percentFormat,
                    greenFormat, Double.valueOf(trainingCompilationLevels.get(level)), "");
        }
        printVerboseInfo("The same method could store information to compile on more than one level. " +
                "Percentages reflect the percentage of methods compiled to this level.");
        printVerboseTip("You can find compilation levels of any method with the command " +
                "'describe -t=Method -i=\"void com.example.Class.method(com.example.Argument, com.example.Argument2)\"'.");


        Double nmethods = getFutureDouble(futureNMethodCount);
        printVerboseInfo("Summarized information of what is inside the Code Cache.");
        printVerboseTip("This section is only available on newer versions of the JDK.");
        if (nmethods > 0) {
            Map<Integer, Integer> compilationLevels = new HashMap<>();
            getFutureElementStream(futureNMethod).forEach(e -> {
                int compilationLevel = ((NMethodObject) e).getCompilationLevel();
                compilationLevels.putIfAbsent(compilationLevel, 0);
                compilationLevels.replace(compilationLevel, compilationLevels.get(compilationLevel) + 1);
            });
            printSectionTitle("Code Cache").println(parent.getTerminal());
            prefix = "  ";
            (new AttributedString(prefix + "> Adapters: ", AttributedStyle.DEFAULT)).print(parent.getTerminal());
            (new AttributedString("" + getFutureLong(futureAdapter), greenFormat)).println(parent.getTerminal());
            (new AttributedString(prefix + "> StubGenBlob: ", AttributedStyle.DEFAULT)).print(parent.getTerminal());
            (new AttributedString("" + getFutureLong(futureStubGenBlob), greenFormat)).println(parent.getTerminal());
            (new AttributedString(prefix + "> SharedBlob: ", AttributedStyle.DEFAULT)).print(parent.getTerminal());
            (new AttributedString("" + getFutureLong(futureSharedBlob), greenFormat)).println(parent.getTerminal());
            (new AttributedString(prefix + "> C1Blob: ", AttributedStyle.DEFAULT)).print(parent.getTerminal());
            (new AttributedString("" + getFutureLong(futureC1Blob), greenFormat)).println(parent.getTerminal());
            (new AttributedString(prefix + "> C2Blob: ", AttributedStyle.DEFAULT)).print(parent.getTerminal());
            (new AttributedString("" + getFutureLong(futureC2Blob), greenFormat)).println(parent.getTerminal());

            double methodsWithNMethods = parent.getInformation()
                    .getMethodsCount(true,  null, null, CommonParameters.ElementsToUse.cached);

            params = new CommonParameters();
            params.setUse(CommonParameters.ElementsToUse.cached);
            params.setExcludePackageName(new String[] {"sun", "java", "jdk"});
            double methodsWithNMethodsNotFromJVM = parent.getInformation()
                    .getMethodsCount(params, null, null, true, Information.getMyself().getPlaygroundObject());
            params = new CommonParameters();
            params.setUse(CommonParameters.ElementsToUse.cached);
            params.setLoaded(WhichRun.production);
            params.setExcludePackageName(new String[] {"sun", "java", "jdk"});
            double methodsWithNMethodsUsed = parent.getInformation()
                    .getMethodsCount(params, null, null, true, Information.getMyself().getPlaygroundObject());
            printSubSectionTitle("Methods").println(parent.getTerminal());
            printVerboseTip("You can explore more about methods with the command 'method'.");
            printPercentage(prefix, "Methods without NMethods", methodsSize, percentFormat,
                    redFormat, methodsSize - methodsWithNMethods , " of total cached methods");
            printVerboseInfo("These are methods that were hot enough during training to be compiled.");
            printPercentage(prefix, "Methods with NMethods", methodsSize, percentFormat,
                    greenFormat, methodsWithNMethods , " of total cached methods");
            printVerboseInfo("These are methods that were not hot enough during training to be compiled but are cached anyway.");
            printPercentage(prefix + "  ", "Used in production", methodsWithNMethodsNotFromJVM, percentFormat,
                    greenFormat, methodsWithNMethodsUsed, " of total methods not from the JVM with nmethods");
            printPercentage(prefix + "  ", "Not used in production", methodsWithNMethodsNotFromJVM, percentFormat,
                    redFormat,methodsWithNMethodsNotFromJVM - methodsWithNMethodsUsed , " of total methods not from the JVM with nmethods");
            (new AttributedString(prefix + "Note that the usage information comes from JFR and may be missing methods called during production.",
                    infoFormat)).println(parent.getTerminal());
            (new AttributedString(prefix + "Note that the usage information comes from JFR and does not consider JDK classes and methods.",
                    infoFormat)).println(parent.getTerminal());

            (new AttributedString(prefix + " > NMethods: ", AttributedStyle.DEFAULT)).println(parent.getTerminal());
            printVerboseInfo("Compiled code stored on the cache");
            prefix = "      ";
            (new AttributedString(prefix + "Total: ", AttributedStyle.DEFAULT)).print(parent.getTerminal());
            (new AttributedString("" + nmethods.intValue(), greenFormat)).println(parent.getTerminal());
            for (Integer level : compilationLevels.keySet().stream().sorted().toList()) {
                printPercentage(prefix, "Tier " + level, nmethods, percentFormat,
                        greenFormat, Double.valueOf(compilationLevels.get(level)), "");
            }

        }
    }

    private static Stream<Element> getFutureElementStream(Future<Stream<Element>> future)  {
        try {
            return future.get();
        } catch (Exception e) {
            return Stream.empty();
        }
    }

    private AttributedString printSectionTitle(String title) {
        return (new AttributedString(title.toUpperCase(Locale.ROOT) + ":", blueFormat));
    }

    private AttributedString printSubSectionTitle(String title) {
        return (new AttributedString("  > " + title + ":", blueFormat));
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

    private void printVerboseInfo(String info) {
        if (verbose) {
            (new AttributedString("  ℹ\uFE0F   " + info, infoFormat)).println(parent.getTerminal());
        }
    }

    private void printVerboseTip(String info) {
        if (hints) {
            (new AttributedString("  \uD83D\uDCA1  " + info, tipFormat)).println(parent.getTerminal());
        }
    }

    private void printPercentage(String prefix, String title, Double total, NumberFormat percentFormat,
            AttributedStyle numStyle, Double partial, String explanation) {
        (new AttributedString(prefix + " -> " + title + ": ", AttributedStyle.DEFAULT)).print(parent.getTerminal());
        (new AttributedString(intFormat.format(partial), numStyle)).print(parent.getTerminal());
        (new AttributedString(" (", AttributedStyle.DEFAULT)).print(parent.getTerminal());
        if (partial == 0) {
            (new AttributedString(percentFormat.format(0), numStyle)).print(parent.getTerminal());}
        else {
            (new AttributedString(percentFormat.format(partial / total), numStyle)).print(parent.getTerminal());
        }
        (new AttributedString(explanation, AttributedStyle.DEFAULT)).print(parent.getTerminal());
        (new AttributedString(")", AttributedStyle.DEFAULT)).println(parent.getTerminal());
    }
}
