package tooling.leyden.commands.logparser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.StringReader;
import java.util.Arrays;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;
import tooling.leyden.aotcache.*;
import tooling.leyden.commands.CommonParameters;
import tooling.leyden.commands.DefaultTest;
import tooling.leyden.commands.LoadFileCommand;

@QuarkusTest
class ProductionLogParserTest extends DefaultTest {

    static ProductionLogParser parser;
    static AOTMapParser aotParser;

    @BeforeAll
    static void init() {
        final var loadFile = new LoadFileCommand();
        loadFile.setParent(getDefaultCommand());
        parser = new ProductionLogParser(loadFile);
        aotParser = new AOTMapParser(loadFile);
    }

    @Test
    void acceptGenericLine() {
        parser.updatePlayground();
        var line = parser.extractLineInformation("[info ][class,load         ] java.lang.Object source: shared objects file");

        assertEquals("info", line.level());
        assertEquals("java.lang.Object source: shared objects file", line.trimmedMessage());
        assertTrue(Arrays.stream(line.tags()).anyMatch(t -> t.equalsIgnoreCase("class")));
        assertTrue(Arrays.stream(line.tags()).anyMatch(t -> t.equalsIgnoreCase("load")));
        assertEquals(2, line.tags().length);

        line = parser.extractLineInformation(
                "[32,382s][warning][aot] Skipping org/hibernate/type/format/jakartajson/JsonBJsonFormatMapper: Failed verification");

        assertEquals("warning", line.level());
        assertEquals("Skipping org/hibernate/type/format/jakartajson/JsonBJsonFormatMapper: Failed verification",
                line.trimmedMessage());
        assertTrue(Arrays.stream(line.tags()).anyMatch(t -> t.equalsIgnoreCase("aot")));
        assertEquals(1, line.tags().length);
    }

    @Test
    void productionLogCheckClassLoad() {
        parser.updatePlayground();
        parser.accept("[info ][class,load         ] java.lang.Object source: shared objects file");
        parser.accept("[info ][class,load         ] java.io.Serializable source: shared objects file");
        parser.accept("[info ][class,load         ] java.lang.Comparable source: shared objects file");
        parser.accept("[info ][class,load         ] java.lang.CharSequence source: shared objects file");
        parser.accept("[info ][class,load         ] java.lang.constant.Constable source: shared objects file");
        parser.accept("[info ][class,load         ] java.lang.Class$$Lambda/0x800000019 source: shared objects file");
        parser.accept("[info ][class,load         ] java.util.ResourceBundle$Control$$Lambda/0x8000000ca source: " +
                "shared objects file");
        parser.accept("[info ][class,load         ] java.util.ResourceBundle$Control$$Lambda/0x8000000cb source: " +
                "shared objects file");
        parser.accept("[info ][class,load         ] java.net.InetAddress$$Lambda/0x800000063 source: shared objects " +
                "file");
        parser.accept("[info ][class,load         ] org.apache.logging.log4j.util" +
                ".PropertiesUtil$Environment$$Lambda/0x0000000805003450 source: org.apache.logging.log4j.util.PropertiesUtil$Environment");
        parser.accept("[info ][class,load         ] org.apache.logging.log4j.util" +
                ".PropertiesUtil$Environment$$Lambda/0x0000000805003678 source: org.apache.logging.log4j.util.PropertiesUtil$Environment");
        parser.accept("[info ][class,load         ] org.apache.logging.log4j.util" +
                ".ServiceLoaderUtil$$Lambda/0x00000008050038a8 source: org.apache.logging.log4j.util.ServiceLoaderUtil");
        parser.accept("[info ][class,load         ] java.lang.invoke.LambdaForm$MH/0x0000000805000800 source: " +
                "__JVM_LookupDefineClass__");
        parser.accept("[info ][class,load         ] org.apache.logging.log4j.spi" +
                ".AbstractLogger$$Lambda/0x0000000805000c00 source: org.apache.logging.log4j.spi.AbstractLogger");
        parser.accept("[info ][class,load         ] org.apache.logging.log4j.util.Strings$$Lambda/0x0000000805001000 " +
                "source: org.apache.logging.log4j.util.Strings");
        parser.accept("[info ][class,load         ] java.lang.invoke.LambdaForm$DMH/0x0000000805001800 source: " +
                "__JVM_LookupDefineClass__");
        parser.accept("[info ][class,load         ] org.apache.logging.log4j.status" +
                ".StatusLogger$PropertiesUtilsDouble$$Lambda/0x0000000805001228 source: org.apache.logging.log4j" +
                ".status.StatusLogger$PropertiesUtilsDouble");

        assertFalse(Information.getMyself().getStatistic().isEmpty());
        assertFalse(Information.getMyself().getAll().isEmpty());

        final int extClasses =
                Information.getMyself().getStatistic("[LOG] Classes not loaded from AOT Cache", null).getValue();
        final int extLambdas =
                Information.getMyself().getStatistic("[LOG] Lambda Methods not loaded from AOT Cache", null).getValue();
        final int classes = Information.getMyself().getStatistic("[LOG] Classes loaded from AOT Cache", null).getValue();
        final int lambdas =
                Information.getMyself().getStatistic("[LOG] Lambda Methods loaded from AOT Cache", null).getValue();

        CommonParameters commonParameters = new CommonParameters();
        commonParameters.setUse(CommonParameters.ElementsToUse.notCached);
        assertEquals(extClasses, Information.getMyself().getElements(commonParameters).count());
        commonParameters.setUse(CommonParameters.ElementsToUse.cached);
        commonParameters.setTypes(new String[] {"Class"});
        assertEquals(classes, Information.getMyself().getElements(commonParameters).count());
        commonParameters.setUse(CommonParameters.ElementsToUse.both);
        assertEquals(extClasses + classes, Information.getMyself().getElements(commonParameters).count());

        assertEquals(8, extClasses);
        assertEquals(6, extLambdas);
        assertEquals(9, classes);
        assertEquals(4, lambdas);

        //Now check individual values
        for (Element e : Information.getMyself().getAll()) {
            assertNull(e.getAddress()); //Log doesn't provide this
            assertNotNull(e.getKey());
            assertNull(e.getSize()); //Log doesn't provide this
            assertEquals("Class", e.getType());
            assertEquals(2, e.getSources().size());
        }

        //Just check we didn't create something unexpectedly
        assertTrue(Information.getMyself().getWarnings().isEmpty());
    }

    @Test
    void warnings() {
        parser.updatePlayground();
        parser.accept("[error][aot] Loading static archive failed.");
        parser.accept("[warning][aot       ] Preload Warning: Verification failed for org.apache.logging.log4j.core" +
                ".async.AsyncLoggerContext");

        assertEquals(2, Information.getMyself().getWarnings().size());

        assertTrue(Information.getMyself().getWarnings().stream().noneMatch(w -> w.getType() == WarningType.CacheCreation));
    }

    @Test
    void statistics() {
        parser.updatePlayground();
        parser.accept("[info ][aot,codecache,init] Loaded 553 AOT code entries from AOT Code Cache");
        parser.accept("[debug][aot,codecache,init]   Adapters:  total=493");
        parser.accept("[debug][aot,codecache,init]   Shared Blobs: total=10");
        parser.accept("[debug][aot,codecache,init]   C1 Blobs: total=20");
        parser.accept("[debug][aot,codecache,init]   C2 Blobs: total=30");
        parser.accept("[debug][aot,codecache,init]   AOT code cache size: 598432 bytes");

        assertEquals(553, Information.getMyself().getStatistic("[LOG] [CodeCache] Loaded AOT code entries", null).getValue());
        assertEquals(493, Information.getMyself().getStatistic("[LOG] [CodeCache] Loaded Adapters", null).getValue());
        assertEquals(10, Information.getMyself().getStatistic("[LOG] [CodeCache] Loaded Shared Blobs", null).getValue());
        assertEquals(20, Information.getMyself().getStatistic("[LOG] [CodeCache] Loaded C1 Blobs", null).getValue());
        assertEquals(30, Information.getMyself().getStatistic("[LOG] [CodeCache] Loaded C2 Blobs", null).getValue());
        assertEquals(598432, Information.getMyself().getStatistic("[LOG] [CodeCache] AOT code cache size", null).getValue());
    }

    @Test
    void whereWereYouLoadedFrom() {
        io.quarkus.narayana.jta.QuarkusTransaction.begin();
        Element e = ElementFactory.getOrCreate("org.cutecats.Test", "Class", null, Information.getMyself().getPlaygroundObject());

        e.setLoaded(Element.WhichRun.Training);
        assertEquals(Element.WhichRun.Training, e.wasLoaded());
        e.setLoaded(Element.WhichRun.Production);
        assertEquals(Element.WhichRun.Both, e.wasLoaded());

        e = ElementFactory.getOrCreate("org.cutecats.Test2", "Class", null, Information.getMyself().getPlaygroundObject());

        e.setLoaded(Element.WhichRun.Production);
        assertEquals(Element.WhichRun.Production, e.wasLoaded());
        e.setLoaded(Element.WhichRun.Training);
        assertEquals(Element.WhichRun.Both, e.wasLoaded());
        e.setLoaded(Element.WhichRun.Training);
        assertEquals(Element.WhichRun.Both, e.wasLoaded());
        e.setLoaded(Element.WhichRun.Production);
        assertEquals(Element.WhichRun.Both, e.wasLoaded());
    }
    @Test
    void nmethodLoaded() {
        String aot = """
                0x0000000800143000: @@ Class             576 java.lang.Math
                0x00000008003eb108: @@ MethodTrainingData 144 int java.lang.Math.floorMod(int, int)
                0x00000008003eb198: @@ Method            104 int java.lang.Math.floorMod(int, int)
                0x00000008003eb200: @@ MethodData        264 int java.lang.Math.floorMod(int, int)
                0x00000008003eb308: @@ CompileTrainingData 88 3 int java.lang.Math.floorMod(int, int)
                0x0000000800a89150: @@ ConstMethod       128 int java.lang.Math.floorMod(int, int)
                0x00007ff883ff82f0: @@ Nmethod           948 level=2 id=523 java.lang.Math.floorMod(II)I
                
                0x000000080011f800: @@ Class             576 java.lang.Object
                0x0000000800401c18: @@ MethodTrainingData 144 void java.lang.Object.<init>()
                0x000000080044c870: @@ MethodData        192 void java.lang.Object.<init>()
                0x000000080044c930: @@ Method            104 void java.lang.Object.<init>()
                0x000000080044c998: @@ CompileTrainingData 88 4 void java.lang.Object.<init>()
                0x000000080044ca28: @@ CompileTrainingData 88 3 void java.lang.Object.<init>()
                0x0000000800a97d70: @@ ConstMethod       88 void java.lang.Object.<init>()
                0x00007ff883ff9610: @@ Nmethod           724 level=2 id=419 java.lang.Object.<init>()V
                0x00007ff883ff3550: @@ Nmethod           724 level=4 id=935 java.lang.Object.<init>()V
                
                0x000000080024b000: @@ Class             608 java.lang.module.ModuleDescriptor
                0x0000000800127c00: @@ Class             736 java.lang.String
                0x000000080024b5c8: @@ Method            104 java.lang.String java.lang.module.ModuleDescriptor.name()
                0x0000000800431758: @@ MethodTrainingData 144 java.lang.String java.lang.module.ModuleDescriptor.name()
                0x00000008004317e8: @@ CompileTrainingData 88 1 java.lang.String java.lang.module.ModuleDescriptor.name()
                0x0000000800870508: @@ ConstMethod       80 java.lang.String java.lang.module.ModuleDescriptor.name()
                0x00007ff883ff8da0: @@ Nmethod           684 level=1 id=466 java.lang.module.ModuleDescriptor.name()Ljava/lang/String;
                
                0x000000080035c400: @@ Class             576 com.ionutbalosin.jvm.performance.benchmarks.miscellaneous.nqueens.backtracking.NQueensBacktracking
                0x0000000800424b48: @@ CompileTrainingData 88 3 boolean com.ionutbalosin.jvm.performance.benchmarks.miscellaneous.nqueens.backtracking.NQueensBacktracking.backtrack(byte[], int, int, int)
                0x0000000800424bd8: @@ MethodTrainingData 144 boolean com.ionutbalosin.jvm.performance.benchmarks.miscellaneous.nqueens.backtracking.NQueensBacktracking.backtrack(byte[], int, int, int)
                0x0000000800424cf8: @@ CompileTrainingData 88 4 boolean com.ionutbalosin.jvm.performance.benchmarks.miscellaneous.nqueens.backtracking.NQueensBacktracking.backtrack(byte[], int, int, int)
                0x000000080044ab00: @@ MethodData        520 boolean com.ionutbalosin.jvm.performance.benchmarks.miscellaneous.nqueens.backtracking.NQueensBacktracking.backtrack(byte[], int, int, int)
                0x000000080044ad08: @@ Method            104 boolean com.ionutbalosin.jvm.performance.benchmarks.miscellaneous.nqueens.backtracking.NQueensBacktracking.backtrack(byte[], int, int, int)
                0x0000000800a97168: @@ ConstMethod       216 boolean com.ionutbalosin.jvm.performance.benchmarks.miscellaneous.nqueens.backtracking.NQueensBacktracking.backtrack(byte[], int, int, int)
                0x00007ff883ff8e30: @@ Nmethod           6640 level=3 id=459 com.ionutbalosin.jvm.performance.benchmarks.miscellaneous.nqueens.backtracking.NQueensBacktracking.backtrack([BIII)Z
                0x00007ff883ff2dd0: @@ Nmethod           4944 level=4 id=975 com.ionutbalosin.jvm.performance.benchmarks.miscellaneous.nqueens.backtracking.NQueensBacktracking.backtrack([BIII)Z
                """;
        String log = """
[info][aot,codecache,nmethod] 213 (A2) 'java.lang.Math.floorMod(II)I' AOT nmethod id: 0x0008562a: loading from AOT Code Cache
[info][aot,codecache,nmethod] 213 (A2) 'java.lang.Math.floorMod(II)I': Loaded nmethod from AOT Code Cache
[info][aot,codecache,nmethod] 225 (A1) 'java.lang.module.ModuleDescriptor.name()Ljava/lang/String;' AOT nmethod id: 0x0004904c: loading from AOT Code Cache
[info][aot,codecache,nmethod] 225 (A1) 'java.lang.module.ModuleDescriptor.name()Ljava/lang/String;': Loaded nmethod from AOT Code Cache
[info][aot,codecache,nmethod] 170 (AP4) 'java.lang.Object.<init>()V' AOT nmethod id: 0x0007c1da: preloading from AOT Code Cache
[info][aot,codecache,nmethod] 170 (AP4) 'java.lang.Object.<init>()V': Loaded nmethod from AOT Code Cache
[info][aot,codecache,nmethod] 614 (A4) 'com.ionutbalosin.jvm.performance.benchmarks.miscellaneous.nqueens.backtracking.NQueensBacktracking.backtrack([BIII)Z' AOT nmethod id: 0x000897c4: loading from AOT Code Cache
[info][aot,codecache,nmethod] 614 (A4) 'com.ionutbalosin.jvm.performance.benchmarks.miscellaneous.nqueens.backtracking.NQueensBacktracking.backtrack([BIII)Z': Loaded nmethod from AOT Code Cache
                """;

        aotParser.updatePlayground();
        BufferedReader reader = new BufferedReader(new StringReader(aot));
        reader.lines().forEach(aotParser::accept);
        aotParser.postProcessing();
        parser.updatePlayground();
        BufferedReader readerLog = new BufferedReader(new StringReader(log));
        readerLog.lines().forEach(parser::accept);
        parser.postProcessing();

        CommonParameters params = new CommonParameters();
        params.setTypes(new String[]{"Method"});
        assertEquals(4, Information.getMyself().getElements(params).count());
        params.setTypes(new String[]{"NMethod"});
        assertEquals(6, Information.getMyself().getElements(params).count());
        var nmethods = Information.getMyself().getElements(params).toList();
        assertEquals(4, nmethods.stream()
                .map(NMethodObject.class::cast)
                .filter(e -> e.isMethodLoaded()).count());
        assertEquals(1, nmethods.stream()
                .map(NMethodObject.class::cast)
                .filter(e -> e.isPreloaded()).count());
        var loaded = nmethods.stream()
                .map(NMethodObject.class::cast)
                .filter(e -> e.isMethodLoaded()).toList();
        assertTrue(loaded.stream().anyMatch(e -> e.getMethod().getKey().equalsIgnoreCase("int java.lang.Math.floorMod(int, int)")));
        assertTrue(loaded.stream().anyMatch(e -> e.getMethod().getKey().equalsIgnoreCase("void java.lang.Object.<init>()")));
        assertTrue(loaded.stream().anyMatch(e -> e.getMethod().getKey().equalsIgnoreCase("java.lang.String java.lang.module.ModuleDescriptor.name()")));
        assertTrue(loaded.stream().anyMatch(e -> e.getMethod().getKey().equalsIgnoreCase("boolean com.ionutbalosin.jvm.performance.benchmarks.miscellaneous.nqueens.backtracking.NQueensBacktracking.backtrack(byte[], int, int, int)")));

        assertTrue(loaded.stream()
                .filter(e -> e.getMethod().getKey().equalsIgnoreCase("int java.lang.Math.floorMod(int, int)"))
                .findAny().get().getDescription("", true, true).toAnsi()
                .contains("It was loaded from the AOT Cache into memory during a training run."));
    }
}
