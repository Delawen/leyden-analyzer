package tooling.leyden.commands.logparser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import io.quarkus.test.junit.QuarkusTest;
import jdk.jfr.Event;
import jdk.jfr.Recording;
import jdk.jfr.StackTrace;
import tooling.leyden.aotcache.Element;
import tooling.leyden.aotcache.Information;
import tooling.leyden.commands.CommonParameters;
import tooling.leyden.commands.DefaultTest;
import tooling.leyden.commands.LoadFileCommand;

@QuarkusTest
class JFRParserTest extends DefaultTest {
    static JFRParser parser;

    @BeforeAll
    static void init() {
        final var loadFile = new LoadFileCommand();
        loadFile.setParent(getDefaultCommand());
        parser = new JFRParser(loadFile, Information.getMyself().getPlayground());
    }

    @Test
    void readsMethodsFromJFR() throws Exception {
        parser.updatePlayground();
        Path file = Path.of(this.getClass().getResource("test.jfr").toURI());
        try {
            parser.parse(file, () -> true);
        } finally {
            Files.deleteIfExists(file);
        }
        io.quarkus.narayana.jta.QuarkusTransaction.joiningExisting().run(() -> parser.actualPostProcessing());

        Map<String, Instant> methods = parser.getMethodsCalled();
        assertTrue(methods.containsKey("void jvm.performance.benchmarks.HelloWorld.main(java.lang.String[])"), methods.keySet().toString());
        assertTrue(methods.containsKey("java.math.BigInteger jvm.performance.benchmarks.HelloWorld.fibonacci()"), methods.keySet().toString());
        assertEquals(0, methods.get("void jvm.performance.benchmarks.HelloWorld.main(java.lang.String[])")
                .compareTo(Instant.parse("2026-12-15T12:28:52.850750306Z")));

    }


    @Test
    void descriptorToKey() {
        assertEquals("void java.lang.Object.<init>()", JFRParser.getIdentifier("java.lang.Object", "<init>", "()V"));
        assertEquals("int java.lang.Math.floorMod(int, int)", JFRParser.getIdentifier("java.lang.Math", "floorMod", "(II)I"));
        assertEquals("boolean a.B.c(byte[], int, long[][], java.lang.String, a.B$Inner[])",
                JFRParser.getIdentifier("a.B", "c", "([BI[[JLjava/lang/String;[La/B$Inner;)Z"));
    }
}
