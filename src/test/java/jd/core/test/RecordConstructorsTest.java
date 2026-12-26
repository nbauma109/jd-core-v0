package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

import org.jd.core.v1.api.loader.Loader;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Regression test for issue #590: the constructors of a record must decompile to
 * source which compiles and behaves as the original, with or without debug
 * information.
 */
public class RecordConstructorsTest extends AbstractTestCase {

    private static final String SOURCE = """
            public record Sample(int low, long high) {
                public Sample {
                    if (low > high) {
                        throw new IllegalArgumentException("low > high");
                    }
                }

                public Sample(int single) {
                    this(single, single);
                }

                public record Span(int low, int high) {
                    public Span(int low, int high) {
                        this.low = Math.min(low, high);
                        this.high = Math.max(low, high);
                    }
                }

                public record Early(int low, int high) {
                    public Early(int low, int high) {
                        if (low > high) {
                            this.low = high;
                            this.high = low;
                            return;
                        }
                        this.low = low;
                        this.high = high;
                    }
                }

                public static String run() {
                    String result = new Sample(1, 2L) + " " + new Sample(3) + " " + new Span(5, 4)
                            + " " + new Early(7, 6) + " " + new Early(8, 9);
                    try {
                        new Sample(2, 1L);
                    } catch (IllegalArgumentException e) {
                        result += " " + e.getMessage();
                    }
                    return result;
                }
            }
            """;

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Override
    protected boolean recompile() {
        return false;
    }

    @Test
    public void testWithDebugInformation() throws Exception {
        check("-g");
    }

    @Test
    public void testWithoutDebugInformation() throws Exception {
        check("-g:none");
    }

    private void check(String debugOption) throws Exception {
        Path original = tmp.newFolder().toPath();
        compile(SOURCE, original, debugOption);

        Loader loader = toZipLoader(original);
        String out = decompile("Sample", loader);
        assertTrue(out, out.matches("(?s).*public Sample\\s*\\{.*"));
        assertTrue(out, out.contains("public Sample(int "));

        Path recompiled = tmp.newFolder().toPath();
        compile(out, recompiled, debugOption);
        assertEquals(out, run(original), run(recompiled));
    }

    private static void compile(String source, Path dir, String debugOption) throws IOException {
        Path src = dir.resolve("Sample.java");
        Files.writeString(src, source, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertEquals(source, 0,
                compiler.run(null, null, null, "-proc:none", debugOption, "-d", dir.toString(), src.toString()));
    }

    private static Object run(Path dir) throws Exception {
        try (URLClassLoader cl = new URLClassLoader(new URL[] { dir.toUri().toURL() })) {
            return cl.loadClass("Sample").getMethod("run").invoke(null);
        }
    }

    private static Loader toZipLoader(Path dir) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos);
                var files = Files.list(dir)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".class")).toList()) {
                zos.putNextEntry(new ZipEntry(p.getFileName().toString()));
                Files.copy(p, zos);
                zos.closeEntry();
            }
        }
        return new ZipLoader(new ByteArrayInputStream(baos.toByteArray()));
    }
}
