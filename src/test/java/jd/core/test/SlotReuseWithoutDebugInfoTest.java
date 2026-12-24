package jd.core.test;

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

import org.apache.bcel.Const;
import org.jd.core.v1.api.loader.Loader;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Regression test for issue #553: when a class is compiled without debug info
 * ({@code -g:none}), reusing a JVM slot for an incompatible reference type
 * (array vs non-array) or reusing enhanced-for synthetic slots in later code
 * must not emit invalid types or {@code ???} placeholders.
 */
public class SlotReuseWithoutDebugInfoTest extends AbstractTestCase {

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
    public void testSlotReuseAcrossArrayAndObjectAndForEach() throws Exception {
        String source = """
                public class SlotReuseSample {
                    public static int combine(String[] items, boolean useArray, boolean fail) {
                        if (useArray) {
                            String[] local = items;
                            int sum = 0;
                            for (int i = 0; i < local.length; i++) {
                                sum += local[i].length();
                            }
                            return sum;
                        } else {
                            StringBuilder sb = new StringBuilder();
                            for (String s : items) {
                                sb.append(s);
                            }
                            try {
                                if (fail) {
                                    throw new IllegalStateException("boom");
                                }
                            } catch (IllegalStateException ex) {
                                String[] parts = ex.getMessage().split("o");
                                int matches = 0;
                                for (int i = 0; i < parts.length; i++) {
                                    matches += parts[i].length();
                                }
                                return matches;
                            }
                            return sb.length();
                        }
                    }
                }
                """;

        Loader loader = compileWithoutDebugInfo("SlotReuseSample", source);
        String out = decompile("SlotReuseSample", loader);
        assertFalse("Unexpected ??? placeholder in:\n" + out, out.contains("???"));

        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve("SlotReuseSample.java");
        Files.writeString(src, out, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertEquals("Recompile failed:\n" + out, 0,
                compiler.run(null, null, null, "-proc:none", "-d", dir.toString(), src.toString()));

        try (URLClassLoader cl = new URLClassLoader(new URL[] { dir.toUri().toURL() })) {
            Class<?> cls = cl.loadClass("SlotReuseSample");
            Method combine = cls.getMethod("combine", String[].class, boolean.class, boolean.class);
            assertEquals(5, combine.invoke(null, new String[] { "hi", "bye" }, true, false));
            assertEquals(5, combine.invoke(null, new String[] { "hi", "bye" }, false, false));
            assertEquals(2, combine.invoke(null, new String[] { "hi", "bye" }, false, true));
        }
    }

    @Test
    public void testAreIncompatibleReferenceSignaturesHelper() throws Exception {
        Method helper = jd.core.process.analyzer.classfile.LocalVariableAnalyzer.class
                .getDeclaredMethod("areIncompatibleReferenceSignatures", String.class, String.class);
        helper.setAccessible(true);

        assertFalse((Boolean) helper.invoke(null, null, "Ljava/lang/String;"));
        assertFalse((Boolean) helper.invoke(null, "Ljava/lang/String;", null));
        assertFalse((Boolean) helper.invoke(null, "[I", "[I"));
        assertFalse((Boolean) helper.invoke(null, "[I", "Ljava/lang/Object;"));
        assertFalse((Boolean) helper.invoke(null, "Ljava/lang/Cloneable;", "[Ljava/lang/String;"));
        assertFalse((Boolean) helper.invoke(null, "[I", "Ljava/io/Serializable;"));
        assertFalse((Boolean) helper.invoke(null, "Ljava/lang/String;", "Ljava/lang/StringBuilder;"));
        assertFalse((Boolean) helper.invoke(null, "TT;", "[I"));
        assertFalse((Boolean) helper.invoke(null, "[I", "TT;"));
        assertTrue((Boolean) helper.invoke(null, "[Lorg/h2/expression/Expression;", "Lorg/h2/result/Row;"));
        assertTrue((Boolean) helper.invoke(null, "Ljava/util/BitSet;", "[Lorg/h2/value/TypeInfo;"));
    }

    @Test
    public void testStoreIndexOfCompactAndWideStores() throws Exception {
        Method helper = jd.core.process.analyzer.instruction.fast.FastInstructionListBuilder.class
                .getDeclaredMethod("storeIndexAt", byte[].class, int.class);
        helper.setAccessible(true);

        assertEquals(1, helper.invoke(null, new byte[] { Const.ASTORE_1 }, 0));
        assertEquals(3, helper.invoke(null, new byte[] { Const.ASTORE_3 }, 0));
        assertEquals(258, helper.invoke(null, new byte[] { (byte) Const.WIDE, Const.ASTORE, 1, 2 }, 0));
        assertEquals(-1, helper.invoke(null, new byte[] { (byte) Const.WIDE, Const.ALOAD, 1, 2 }, 0));
        assertEquals(-1, helper.invoke(null, new byte[] { (byte) Const.WIDE, Const.ASTORE }, 0));
    }

    private Loader compileWithoutDebugInfo(String className, String source) throws IOException {
        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve(className + ".java");
        Files.writeString(src, source, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        int rc = compiler.run(null, null, null, "-proc:none", "-g:none", "-d", dir.toString(), src.toString());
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
