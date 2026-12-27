package jd.core.test;

import static org.junit.Assert.assertEquals;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.tools.ToolProvider;

import org.h2.Driver;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import jd.core.preferences.Preferences;
import jd.core.printer.PrinterImpl;
import jd.core.process.DecompilerImpl;

/** End-to-end regression for the real class reported in #554, using its original library dependencies. */
public class H2SortedTempResultRecompilationTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void recompileSortedTempResult() throws Exception {
        Path jar = Path.of(Driver.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Preferences preferences = new Preferences();
        preferences.setRealignmentLineNumber(true);
        preferences.setShowLineNumbers(false);
        preferences.setWriteMetaData(false);
        String output;
        try (InputStream input = Files.newInputStream(jar)) {
            output = new PrinterImpl(preferences).buildDecompiledOutput(new ZipLoader(input),
                    "org/h2/mvstore/db/MVSortedTempResult", preferences, new DecompilerImpl());
        }
        Path dir = tmp.newFolder().toPath();
        Path source = dir.resolve("MVSortedTempResult.java");
        Files.writeString(source, output, StandardCharsets.UTF_8);
        assertEquals(output, 0, ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "--release", "11", "-proc:none", "-classpath", jar.toString(), "-d", dir.toString(), source.toString()));
    }
}
