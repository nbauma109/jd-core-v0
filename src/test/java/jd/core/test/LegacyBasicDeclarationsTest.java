package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.tools.ToolProvider;

import org.jd.core.v1.util.ZipLoader;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import jd.core.preferences.Preferences;
import jd.core.printer.PrinterImpl;
import jd.core.process.DecompilerImpl;

/** Covers legacy declarations, including discarded values, class literals and array initializers. */
public class LegacyBasicDeclarationsTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void originalFixture() throws Exception {
        // From nbauma109/jd-core@e2e4ce4, src/test/resources/zip/data-java-jdk-1.3.1.zip.
        assertRecompiles("/basic-declarations-jdk1.3.1-original.jar", "declarations(int i)");
    }

    @Test
    public void updatedFixture() throws Exception {
        // From nbauma109/jd-core@85f35bb, same archive: declarations has an additional long parameter.
        assertRecompiles("/basic-declarations-jdk1.3.1.jar", "declarations(int i, long long12)");
    }

    @Test
    public void harmonyFixture() throws Exception {
        // From nbauma109/jd-core@e2e4ce4, src/test/resources/zip/data-java-harmony-jdk-r533500.zip.
        for (boolean realign : new boolean[] {false, true}) {
            String output = assertRecompiles("/basic-declarations-harmony.jar", "declarations(int i)", realign);
            assertTrue(output, output.contains("doSomething(String.class, new String[]"));
            assertTrue(output, output.contains("= String.class;"));
            assertTrue(output, output.contains("= 50 / (25 + (i = 789));"));
        }
    }

    private void assertRecompiles(String resource, String signature) throws Exception {
        assertRecompiles(resource, signature, true);
    }

    private String assertRecompiles(String resource, String signature, boolean realign) throws Exception {
        Preferences preferences = new Preferences();
        preferences.setRealignmentLineNumber(realign);
        preferences.setShowLineNumbers(false);
        preferences.setWriteMetaData(false);
        String output;
        try (InputStream input = getClass().getResourceAsStream(resource)) {
            assertNotNull(resource, input);
            output = new PrinterImpl(preferences).buildDecompiledOutput(new ZipLoader(input),
                    "org/jd/core/test/Basic", preferences, new DecompilerImpl());
        }
        assertTrue(output, output.contains(signature));
        Path dir = tmp.newFolder().toPath();
        Path file = dir.resolve("Basic.java");
        Files.writeString(file, output, StandardCharsets.UTF_8);
        assertEquals(output, 0, ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "--release", "8", "-proc:none", "-d", dir.toString(), file.toString()));
        return output;
    }
}
