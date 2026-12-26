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
import org.apache.bcel.Repository;
import org.jd.core.v1.api.loader.Loader;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import jd.core.model.classfile.LocalVariable;
import jd.core.model.classfile.LocalVariables;
import jd.core.model.instruction.bytecode.instruction.AStore;
import jd.core.model.instruction.bytecode.instruction.IndexInstruction;
import jd.core.process.analyzer.instruction.fast.FastInstructionListBuilder;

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
    public void testEnhancedForArraySlotReusedForAnotherArrayType() throws Exception {
        String source = """
                public class ArraySlotReuse {
                    public static int total(String[] names, boolean flag) {
                        int total = 0;
                        for (String n : names) {
                            total += n.length();
                        }
                        if (flag) {
                            int[] counts = new int[names.length];
                            for (int c : counts) {
                                total += c;
                            }
                            counts[0] = 1;
                            total += counts[0];
                        }
                        return total;
                    }
                }
                """;

        Loader loader = compileWithoutDebugInfo("ArraySlotReuse", source);
        String out = decompile("ArraySlotReuse", loader);
        assertFalse("Unexpected ??? placeholder in:\n" + out, out.contains("???"));

        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve("ArraySlotReuse.java");
        Files.writeString(src, out, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertEquals("Recompile failed:\n" + out, 0,
                compiler.run(null, null, null, "-proc:none", "-d", dir.toString(), src.toString()));

        try (URLClassLoader cl = new URLClassLoader(new URL[] { dir.toUri().toURL() })) {
            Method total = cl.loadClass("ArraySlotReuse").getMethod("total", String[].class, boolean.class);
            assertEquals(3, total.invoke(null, new String[] { "ab", "c" }, false));
            assertEquals(4, total.invoke(null, new String[] { "ab", "c" }, true));
        }
    }

    @Test
    public void testObjectArrayReassignedWithNestedPrimitiveArrayInLoop() throws Exception {
        String source = """
                public class CovariantArrayLoop {
                    public static int total(Object[] input) {
                        // Arguments are never split, so the loop reassigns a local copy
                        Object[] values = input;
                        int total = 0;
                        for (int i = 0; i < 2; i++) {
                            total += values.length;
                            values = new int[1][1];
                        }
                        return total;
                    }
                }
                """;

        Loader loader = compileWithoutDebugInfo("CovariantArrayLoop", source);
        String out = decompile("CovariantArrayLoop", loader);

        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve("CovariantArrayLoop.java");
        Files.writeString(src, out, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertEquals("Recompile failed:\n" + out, 0,
                compiler.run(null, null, null, "-proc:none", "-d", dir.toString(), src.toString()));

        try (URLClassLoader cl = new URLClassLoader(new URL[] { dir.toUri().toURL() })) {
            Method total = cl.loadClass("CovariantArrayLoop").getMethod("total", Object[].class);
            assertEquals(out, 4, total.invoke(null, (Object) new Object[3]));
        }
    }

    @Test
    public void testPrimitiveArraysAssignedToOneVariableAcrossBranches() throws Exception {
        String source = """
                public class JoinedArrays {
                    public static int conditional(boolean flag) {
                        Object[] values = new int[1][1];
                        if (flag) {
                            values = new long[2][1];
                        }
                        return values.length;
                    }

                    public static int either(boolean flag) {
                        Object[] values;
                        if (flag) {
                            values = new int[3][1];
                        } else {
                            values = new long[4][1];
                        }
                        return values.length;
                    }

                    public static String unrelated(boolean flag) {
                        Object value = new int[1];
                        if (flag) {
                            value = new long[1];
                        }
                        return value.getClass().getSimpleName();
                    }
                }
                """;

        Loader loader = compileWithoutDebugInfo("JoinedArrays", source);
        String out = decompile("JoinedArrays", loader);

        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve("JoinedArrays.java");
        Files.writeString(src, out, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertEquals("Recompile failed:\n" + out, 0,
                compiler.run(null, null, null, "-proc:none", "-d", dir.toString(), src.toString()));

        try (URLClassLoader cl = new URLClassLoader(new URL[] { dir.toUri().toURL() })) {
            Class<?> cls = cl.loadClass("JoinedArrays");
            Method conditional = cls.getMethod("conditional", boolean.class);
            assertEquals(out, 1, conditional.invoke(null, false));
            assertEquals(out, 2, conditional.invoke(null, true));
            Method either = cls.getMethod("either", boolean.class);
            assertEquals(out, 3, either.invoke(null, true));
            assertEquals(out, 4, either.invoke(null, false));
            Method unrelated = cls.getMethod("unrelated", boolean.class);
            assertEquals(out, "int[]", unrelated.invoke(null, false));
            assertEquals(out, "long[]", unrelated.invoke(null, true));
        }
    }

    @Test
    public void testSlotReusedAfterAnArrayKeepsSeparateVariables() throws Exception {
        String source = """
                public class ExpiredSlots {
                    public static int strings(boolean flag, int size) {
                        int total = 0;
                        {
                            int[] old = new int[size];
                            total += old.length;
                        }
                        {
                            String next = "abc";
                            if (flag) {
                                next = "defg";
                            }
                            total += next.length();
                        }
                        return total;
                    }

                    public static int dimensions(Object[] input, int size) {
                        int total = 0;
                        {
                            Object[] first = input;
                            total += first.length;
                        }
                        {
                            int[][] second = new int[size][size];
                            total += second[0][0] + second.length;
                        }
                        return total;
                    }

                    public static int otherBranch(Object[] input, boolean flag) {
                        Object[] values = input;
                        if (flag) {
                            values = new int[1][1];
                            return values.length;
                        }
                        return values.length;
                    }
                }
                """;

        Loader loader = compileWithoutDebugInfo("ExpiredSlots", source);
        String out = decompile("ExpiredSlots", loader);

        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve("ExpiredSlots.java");
        Files.writeString(src, out, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertEquals("Recompile failed:\n" + out, 0,
                compiler.run(null, null, null, "-proc:none", "-d", dir.toString(), src.toString()));

        try (URLClassLoader cl = new URLClassLoader(new URL[] { dir.toUri().toURL() })) {
            Class<?> cls = cl.loadClass("ExpiredSlots");
            Method strings = cls.getMethod("strings", boolean.class, int.class);
            assertEquals(out, 5, strings.invoke(null, false, 2));
            assertEquals(out, 6, strings.invoke(null, true, 2));
            Method dimensions = cls.getMethod("dimensions", Object[].class, int.class);
            assertEquals(out, 5, dimensions.invoke(null, new Object[3], 2));
            Method otherBranch = cls.getMethod("otherBranch", Object[].class, boolean.class);
            assertEquals(out, 3, otherBranch.invoke(null, new Object[3], false));
            assertEquals(out, 1, otherBranch.invoke(null, new Object[3], true));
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
        assertTrue((Boolean) helper.invoke(null, "[Ljava/lang/String;", "[I"));
        assertTrue((Boolean) helper.invoke(null, "[I", "[J"));
        assertFalse((Boolean) helper.invoke(null, "[Ljava/lang/Object;", "[Ljava/lang/String;"));
        assertFalse((Boolean) helper.invoke(null, "[Ljava/lang/Object;", "[[I"));
        assertFalse((Boolean) helper.invoke(null, "[[Ljava/lang/Cloneable;", "[[[J"));
        assertTrue((Boolean) helper.invoke(null, "[Ljava/lang/Object;", "[I"));
        assertTrue((Boolean) helper.invoke(null, "[[I", "[Ljava/lang/Object;"));
    }

    @Test
    public void testStoreIndexOfCompactAndWideStores() throws Exception {
        Method helper = FastInstructionListBuilder.class
                .getDeclaredMethod("storeIndexAt", byte[].class, int.class);
        helper.setAccessible(true);

        assertEquals(1, helper.invoke(null, new byte[] { Const.ASTORE_1 }, 0));
        assertEquals(3, helper.invoke(null, new byte[] { Const.ASTORE_3 }, 0));
        assertEquals(258, helper.invoke(null, new byte[] { (byte) Const.WIDE, Const.ASTORE, 1, 2 }, 0));
        assertEquals(-1, helper.invoke(null, new byte[] { (byte) Const.WIDE, Const.ALOAD, 1, 2 }, 0));
        assertEquals(-1, helper.invoke(null, new byte[] { (byte) Const.WIDE, Const.ASTORE }, 0));
    }

    @Test
    public void testStoreScanSkipsOtherSlotsAndStopsAtTheEndOfTheCode() throws Exception {
        Method helper = FastInstructionListBuilder.class
                .getDeclaredMethod("findFirstStoreOffsetAtOrAfter", byte[].class, int.class, int.class);
        helper.setAccessible(true);
        byte[] code = { Const.ASTORE_1, Const.ISTORE, 2, Const.LSTORE, 3, Const.FSTORE, 4,
                Const.DSTORE, 5, (byte) Const.WIDE, (byte) Const.IINC, 0, 6, 0, 1, (byte) Const.RETURN };

        // The increment of 426 ends with the value of TABLESWITCH, which must not be read as an opcode
        byte[] wideIncrement = { (byte) Const.WIDE, (byte) Const.IINC, 0, 6, 1, (byte) Const.TABLESWITCH,
                Const.ASTORE_1, (byte) Const.RETURN };

        assertEquals(6, helper.invoke(null, wideIncrement, 0, 1));
        assertEquals(1, helper.invoke(null, code, 0, 2));
        assertEquals(7, helper.invoke(null, code, 0, 5));
        assertEquals(-1, helper.invoke(null, code, 0, 6));
        assertEquals(-1, helper.invoke(null, code, code.length, 1));
        assertEquals(-1, helper.invoke(null, null, 0, 1));
        assertEquals(-1, helper.invoke(null, new byte[] { Const.ASTORE }, 0, 1));
    }

    @Test
    public void testLoopLocalWithoutALaterStoreIsRemoved() throws Exception {
        Method helper = FastInstructionListBuilder.class.getDeclaredMethod("removeLocalVariable",
                jd.core.model.classfile.Method.class, IndexInstruction.class, int.class);
        helper.setAccessible(true);
        // Object.<init> stores no local variable, so nothing can restart the range
        jd.core.model.classfile.Method method = new jd.core.model.classfile.Method(
                Repository.lookupClass(Object.class).getMethods()[0]);
        method.setLocalVariables(new LocalVariables());
        method.getLocalVariables().add(new LocalVariable(0, 10, 1, 1, 1));

        helper.invoke(null, method, new AStore(Const.ASTORE, 0, 0, 1, null), 1);

        assertEquals(0, method.getLocalVariables().size());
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
