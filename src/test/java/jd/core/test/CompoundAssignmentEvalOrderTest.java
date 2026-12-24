package jd.core.test;

import static org.junit.Assert.assertEquals;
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
 * Regression test for issue #548: reading a local variable in one argument and
 * modifying it with a compound assignment in a subsequent argument must keep
 * left-to-right evaluation order (e.g. {@code parseInt(date, offset, offset += 4)}).
 */
public class CompoundAssignmentEvalOrderTest extends AbstractTestCase {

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
    public void testCompoundAssignmentArgumentOrderAndRuntime() throws Exception {
        String source = """
                public class IsoLike {
                    public static int[] parseDate(String date) {
                        int offset = 0;
                        int year = parseInt(date, offset, offset += 4);
                        offset++;
                        int month = parseInt(date, offset, offset += 2);
                        offset++;
                        int day = parseInt(date, offset, offset += 2);
                        return new int[] { year, month, day };
                    }

                    public static int[] decrementRange(int pos) {
                        return new int[] { span(pos, pos -= 2), pos };
                    }

                    private static int parseInt(String s, int begin, int end) {
                        return Integer.parseInt(s.substring(begin, end));
                    }

                    private static int span(int before, int after) {
                        return before - after;
                    }
                }
                """;

        Loader loader = compileToZipLoader("IsoLike", source);
        String decompiled = decompile("IsoLike", loader);
        assertTrue(decompiled, decompiled.contains("parseInt(date, offset, offset += 4)"));
        assertTrue(decompiled, decompiled.contains("parseInt(date, offset, offset += 2)"));
        assertTrue(decompiled, decompiled.contains("span(pos, pos -= 2)"));

        // Recompile and verify runtime behavior matches original semantics.
        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve("IsoLike.java");
        Files.writeString(src, decompiled, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertEquals(0, compiler.run(null, null, null, "-proc:none", "-d", dir.toString(), src.toString()));

        try (URLClassLoader cl = new URLClassLoader(new URL[] { dir.toUri().toURL() })) {
            Class<?> cls = cl.loadClass("IsoLike");
            Method parseDate = cls.getMethod("parseDate", String.class);
            int[] ymd = (int[]) parseDate.invoke(null, "2024-12-31");
            assertEquals(2024, ymd[0]);
            assertEquals(12, ymd[1]);
            assertEquals(31, ymd[2]);

            Method dec = cls.getMethod("decrementRange", int.class);
            int[] range = (int[]) dec.invoke(null, 10);
            assertEquals(2, range[0]);
            assertEquals(8, range[1]);
        }
    }

    @Test
    public void testIIncFactoryFollowedByUnjumpedILoad() throws Exception {
        java.lang.reflect.Method helper =
                jd.core.process.analyzer.instruction.bytecode.factory.IIncFactory.class
                        .getDeclaredMethod("isFollowedByUnjumpedILoad", byte[].class, boolean[].class, int.class, int.class);
        helper.setAccessible(true);

        boolean[] noJump = { false, false };
        boolean[] jumpAt0 = { true, false };

        // Out of bounds or jump target
        assertEquals(Boolean.FALSE, helper.invoke(null, new byte[] { 0 }, noJump, 1, 1));
        assertEquals(Boolean.FALSE, helper.invoke(null, new byte[] { (byte) org.apache.bcel.Const.ILOAD_1 }, jumpAt0, 0, 1));
        // Short ILOAD_1 (matching) and ILOAD_2 (non-matching)
        assertEquals(Boolean.TRUE, helper.invoke(null, new byte[] { (byte) org.apache.bcel.Const.ILOAD_1 }, noJump, 0, 1));
        assertEquals(Boolean.FALSE, helper.invoke(null, new byte[] { (byte) org.apache.bcel.Const.ILOAD_2 }, noJump, 0, 1));
        // Generic ILOAD <index> including unsigned slot 200 (matching, non-matching, truncated)
        assertEquals(Boolean.TRUE, helper.invoke(null, new byte[] { (byte) org.apache.bcel.Const.ILOAD, (byte) 200 }, noJump, 0, 200));
        assertEquals(Boolean.FALSE, helper.invoke(null, new byte[] { (byte) org.apache.bcel.Const.ILOAD, 6 }, noJump, 0, 5));
        assertEquals(Boolean.FALSE, helper.invoke(null, new byte[] { (byte) org.apache.bcel.Const.ILOAD }, noJump, 0, 5));
        // Unrelated opcode
        assertEquals(Boolean.FALSE, helper.invoke(null, new byte[] { (byte) org.apache.bcel.Const.NOP }, noJump, 0, 1));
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
