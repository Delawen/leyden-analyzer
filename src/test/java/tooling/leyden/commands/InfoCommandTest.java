package tooling.leyden.commands;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tooling.leyden.aotcache.Information;

import java.io.File;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class InfoCommandTest extends DefaultTest {

    private static InfoCommand command;

    @BeforeEach
    void loadExampleData() throws Exception {
        command = new InfoCommand();
        command.parent = getDefaultCommand();
        command.verbose = true;
        command.hints = true;

        File file = new File(InfoCommandTest.class.getResource("logparser/aot.map").getPath());
        getSystemRegistry().execute("load aotCache " + file.getAbsolutePath().replace('\\', '/'));
        file = new File(InfoCommandTest.class.getResource("logparser/test-production.log").getPath());
        getSystemRegistry().execute("load productionLog " + file.getAbsolutePath().replace('\\', '/'));
        file = new File(InfoCommandTest.class.getResource("logparser/test.jfr").getPath());
        getSystemRegistry().execute("load productionJFR " + file.getAbsolutePath().replace('\\', '/'));
    }

    @Test
    void printToCompareNoRealTestUsefulForWeirdDebugs() throws Exception {
        System.out.println("SUMMARY: ");
        System.out.println("-------");
        System.out.println(command.printSummary().toAnsi());
        System.out.println("-------");
        System.out.println("COUNT: ");
        System.out.println("-------");
        System.out.println(command.count().toAnsi());
        System.out.println("-------");
    }

    @Test
    void smokeSummaryTest() {
        var output = command.printSummary().toAnsi();
        assertTrue(output.contains("PRODUCTION RUN:"));
        assertTrue(output.contains("This section reflects how the production run performed."));
        assertTrue(output.contains("You can find them with the command"));
        assertTrue(output.contains("> Classes:"));
        assertTrue(output.contains("-> Cached:"));
        assertTrue(output.contains("Not Cached:"));
        assertTrue(output.contains("> Lambda Methods:"));
        assertTrue(output.contains("-> Cached:"));
        assertTrue(output.contains("-> Not Cached:"));
        assertTrue(output.contains("AOT CACHE:"));
        assertTrue(output.contains("> Metadata:"));
        assertTrue(output.contains("-> Cached and not used:"));
        assertTrue(output.contains("-> KlassTrainingData:"));
        assertTrue(output.contains("> Methods:"));
        assertTrue(output.contains("-> MethodCounters:"));
        assertTrue(output.contains("-> MethodData:"));
        assertTrue(output.contains("-> MethodTrainingData:"));
        assertTrue(output.contains("> Objects:"));
        assertTrue(output.contains("-> Total:"));
        assertTrue(output.contains("-> AOT-inited:"));
        assertTrue(output.contains("-> java.lang.Class instances:"));
        assertTrue(output.contains("-> java.lang.String instances:"));
        assertTrue(output.contains("> CompileTrainingData:"));
    }

    @Test
    void countTest() {
        var output = command.count().toAnsi();

        var info = Information.getMyself()
                .getDetailedCount(Information.getMyself().getPlaygroundObject());

        //smoke: make sure the previous function does indeed work
        assertFalse(info.isEmpty());

        for (Map.Entry<String, Long> entry : info.entrySet()) {
            assertTrue(output.contains(String.format("%1$25s", entry.getKey()) + " => " + entry.getValue()));
        }
    }

}
