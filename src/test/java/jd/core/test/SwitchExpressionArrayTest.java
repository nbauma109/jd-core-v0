package jd.core.test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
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
 * Regression test for issue #549: switch-expression arms returning initialized
 * arrays must reconstruct {@code new T[] { ... }} instead of undeclared {@code tmp} locals.
 */
public class SwitchExpressionArrayTest extends AbstractTestCase {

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
    public void testSwitchExpressionReturningInitializedArrays() throws Exception {
        String source = """
                public class AsyncSelectorLike {
                    public enum Mode { PROXY, ASPECTJ }

                    public static String[] selectImports(Mode mode) {
                        return switch (mode) {
                            case PROXY -> new String[] { "a.B" };
                            case ASPECTJ -> new String[] { "c.D" };
                        };
                    }

                    public static int[] selectNumbers(Mode mode) {
                        return switch (mode) {
                            case PROXY -> new int[] { 1, 2 };
                            case ASPECTJ -> new int[] { 3, 4 };
                        };
                    }
                }
                """;

        Loader loader = compileToZipLoader("AsyncSelectorLike", source);
        String out = decompile("AsyncSelectorLike", loader);
        assertFalse(out, out.contains("tmp"));
        assertTrue(out, out.contains("new String[] { \"a.B\" }") || out.contains("\"a.B\""));
        assertTrue(out, out.contains("new String[] { \"c.D\" }") || out.contains("\"c.D\""));

        // Recompile and verify runtime semantics.
        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve("AsyncSelectorLike.java");
        Files.writeString(src, out, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertEquals(0, compiler.run(null, null, null, "-proc:none", "-d", dir.toString(), src.toString()));

        try (URLClassLoader cl = new URLClassLoader(new URL[] { dir.toUri().toURL() })) {
            Class<?> cls = cl.loadClass("AsyncSelectorLike");
            Class<?> modeCls = cl.loadClass("AsyncSelectorLike$Mode");
            Object proxy = Enum.valueOf((Class<Enum>) modeCls, "PROXY");
            Object aspectj = Enum.valueOf((Class<Enum>) modeCls, "ASPECTJ");
            Method selectImports = cls.getMethod("selectImports", modeCls);
            assertArrayEquals(new String[] { "a.B" }, (String[]) selectImports.invoke(null, proxy));
            assertArrayEquals(new String[] { "c.D" }, (String[]) selectImports.invoke(null, aspectj));
            Method selectNumbers = cls.getMethod("selectNumbers", modeCls);
            assertArrayEquals(new int[] { 1, 2 }, (int[]) selectNumbers.invoke(null, proxy));
            assertArrayEquals(new int[] { 3, 4 }, (int[]) selectNumbers.invoke(null, aspectj));
        }
    }

    private Loader compileToZipLoader(String className, String source) throws IOException {
        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve(className + ".java");
        Files.writeString(src, source, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        int rc = compiler.run(null, null, null, "-proc:none", "-g", "-d", dir.toString(), src.toString());
        if (rc != 0) {
            throw new AssertionError("javac failed with exit code " + rc);
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos);
                Stream<Path> files = Files.walk(dir)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".class")).toList()) {
                String entry = dir.relativize(p).toString().replace('\\', '/');
                zos.putNextEntry(new ZipEntry(entry));
                Files.copy(p, zos);
                zos.closeEntry();
            }
        }
        return new ZipLoader(new ByteArrayInputStream(baos.toByteArray()));
    }
}
