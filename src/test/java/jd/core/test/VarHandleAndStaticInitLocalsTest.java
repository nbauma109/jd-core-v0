package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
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
import org.eclipse.jdt.core.compiler.batch.BatchCompiler;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Regression test for issue #552:
 * <ol>
 *   <li>Signature-polymorphic {@code VarHandle} / {@code MethodHandle} calls returning primitives
 *       must retain their explicit call-site return cast.</li>
 *   <li>Local variables assigned in branches of a static initializer and read afterwards must
 *       be declared in the enclosing scope instead of inside each branch.</li>
 * </ol>
 */
public class VarHandleAndStaticInitLocalsTest extends AbstractTestCase {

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
    public void testVarHandleCastAndStaticInitializerBranchLocals() throws Exception {
        String source = """
                import java.lang.invoke.MethodHandle;
                import java.lang.invoke.MethodHandles;
                import java.lang.invoke.MethodType;
                import java.lang.invoke.VarHandle;
                import java.nio.ByteOrder;

                public class StringHelperLike {
                    static final VarHandle VH_LE_INT = MethodHandles.byteArrayViewVarHandle(int[].class, ByteOrder.LITTLE_ENDIAN);
                    static final MethodHandle MH_ABS;
                    public static final long MIXED;

                    static {
                        try {
                            MH_ABS = MethodHandles.lookup().findStatic(Math.class, "abs", MethodType.methodType(int.class, int.class));
                        } catch (ReflectiveOperationException e) {
                            throw new ExceptionInInitializerError(e);
                        }
                        String prop = System.getProperty("no.such.seed");
                        long x0;
                        long x1;
                        if (prop != null) {
                            x0 = Long.parseLong(prop, 16);
                            x1 = x0;
                        } else {
                            try {
                                x0 = 11L;
                                x1 = 22L;
                            } catch (RuntimeException e) {
                                x0 = 33L;
                                x1 = 44L;
                            }
                        }
                        for (int i = 0; i < 3; i++) {
                            long s1 = x0;
                            long s0 = x1;
                            x0 = s0;
                            s1 ^= s1 << 23;
                            x1 = s1 ^ s0 ^ (s1 >>> 17) ^ (s0 >>> 26);
                        }
                        MIXED = x0 ^ x1;
                    }

                    public static int readLeInt(byte[] data, int i) {
                        int k1 = (int) VH_LE_INT.get(data, i);
                        return k1;
                    }

                    public static int absViaHandle(int v) throws Throwable {
                        return (int) MH_ABS.invokeExact(v);
                    }

                    public static void setLeInt(byte[] data, int i, int v) {
                        VH_LE_INT.set(data, i, v);
                    }

                    public static void compareAndSetLeInt(byte[] data, int i, int v) {
                        VH_LE_INT.compareAndSet(data, i, 0, v);
                    }

                    public static Object getBoxed(byte[] data, int i) {
                        return VH_LE_INT.get(data, i);
                    }
                }
                """;

        Loader loader = compileToZipLoader("StringHelperLike", source);
        String out = decompile("StringHelperLike", loader);
        assertTrue(out, out.contains("(int)VH_LE_INT.get(data, i)"));
        assertTrue(out, out.contains("(int)MH_ABS.invokeExact(v)"));

        // A cast is not a statement
        assertTrue(out, out.contains("VH_LE_INT.compareAndSet(data, i, 0, v);"));
        assertFalse(out, out.contains("(boolean)VH_LE_INT"));

        // Recompile and verify runtime semantics.
        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve("StringHelperLike.java");
        Files.writeString(src, out, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertEquals(0, compiler.run(null, null, null, "-proc:none", "-d", dir.toString(), src.toString()));

        try (URLClassLoader cl = new URLClassLoader(new URL[] { dir.toUri().toURL() })) {
            Class<?> cls = cl.loadClass("StringHelperLike");
            Method readLeInt = cls.getMethod("readLeInt", byte[].class, int.class);
            byte[] bytes = { 0x01, 0x02, 0x03, 0x04 };
            assertEquals(0x04030201, readLeInt.invoke(null, bytes, 0));
            assertNotEquals(0L, cls.getField("MIXED").getLong(null));
        }
    }

    @Test
    public void testCastsSurviveAnonymousClassArgumentsAndShadowedWrapperNames() throws Exception {
        String source = """
                import java.lang.invoke.MethodHandle;

                public class AnonymousArgument {
                    public static int run(MethodHandle handle) throws Throwable {
                        return (int) handle.invoke((Object) new Object() {
                            @Override
                            public String toString() {
                                return "7";
                            }
                        });
                    }

                    public static void discard(MethodHandle handle) throws Throwable {
                        handle.invoke((Object) "x");
                    }
                }
                """;
        Loader loader = compileToZipLoader("AnonymousArgument", source);
        String out = decompile("AnonymousArgument", loader);
        assertTrue(out, out.contains("(int)handle.invoke("));
        assertEquals(out, 1, out.split("\\(int\\)", -1).length - 1);

        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve("AnonymousArgument.java");
        Files.writeString(src, out, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertEquals("Recompile failed:\n" + out, 0,
                compiler.run(null, null, null, "-proc:none", "-d", dir.toString(), src.toString()));
    }

    @Test
    public void testSignaturePolymorphicCastSignatureBranches() throws Exception {
        Loader loader = compileToZipLoader("PolyHost", "public class PolyHost {}");
        jd.core.model.classfile.ClassFile cf =
                jd.core.process.deserializer.ClassFileDeserializer.deserialize(loader, "PolyHost");
        jd.core.model.classfile.ConstantPool cp = cf.getConstantPool();

        int vhClass = cp.addConstantClass(cp.addConstantUtf8("java/lang/invoke/VarHandle"));
        int mhClass = cp.addConstantClass(cp.addConstantUtf8("java/lang/invoke/MethodHandle"));
        int strClass = cp.addConstantClass(cp.addConstantUtf8("java/lang/String"));
        int nameIdx = cp.addConstantUtf8("get");
        int intDesc = cp.addConstantUtf8("()I");
        int voidDesc = cp.addConstantUtf8("()V");
        int objDesc = cp.addConstantUtf8("()Ljava/lang/Object;");
        int emptyRetDesc = cp.addConstantUtf8("()");
        int malformedDesc = cp.addConstantUtf8("invalid");

        Method helper = jd.core.process.writer.visitor.SourceWriterVisitor.class
                .getDeclaredMethod("signaturePolymorphicCastSignature",
                        jd.core.model.classfile.ConstantPool.class,
                        int.class,
                        org.apache.bcel.classfile.ConstantCP.class,
                        org.apache.bcel.classfile.ConstantNameAndType.class);
        helper.setAccessible(true);

        var intNat = new org.apache.bcel.classfile.ConstantNameAndType(nameIdx, intDesc);
        var voidNat = new org.apache.bcel.classfile.ConstantNameAndType(nameIdx, voidDesc);
        var objNat = new org.apache.bcel.classfile.ConstantNameAndType(nameIdx, objDesc);
        var emptyNat = new org.apache.bcel.classfile.ConstantNameAndType(nameIdx, emptyRetDesc);
        var badNat = new org.apache.bcel.classfile.ConstantNameAndType(nameIdx, malformedDesc);
        var vhRef = new org.apache.bcel.classfile.ConstantMethodref(vhClass, 0);
        var mhRef = new org.apache.bcel.classfile.ConstantMethodref(mhClass, 0);
        var strRef = new org.apache.bcel.classfile.ConstantMethodref(strClass, 0);

        assertNull(helper.invoke(null, cp, org.apache.bcel.Const.INVOKESPECIAL, vhRef, intNat));
        assertNull(helper.invoke(null, cp, org.apache.bcel.Const.INVOKEVIRTUAL, strRef, intNat));
        assertNull(helper.invoke(null, cp, org.apache.bcel.Const.INVOKEVIRTUAL, vhRef, voidNat));
        assertNull(helper.invoke(null, cp, org.apache.bcel.Const.INVOKEVIRTUAL, vhRef, objNat));
        assertNull(helper.invoke(null, cp, org.apache.bcel.Const.INVOKEVIRTUAL, vhRef, emptyNat));
        assertNull(helper.invoke(null, cp, org.apache.bcel.Const.INVOKEVIRTUAL, vhRef, badNat));
        assertEquals("I", helper.invoke(null, cp, org.apache.bcel.Const.INVOKEVIRTUAL, vhRef, intNat));
        var invokeNat = new org.apache.bcel.classfile.ConstantNameAndType(cp.addConstantUtf8("invokeExact"), intDesc);
        assertEquals("I", helper.invoke(null, cp, org.apache.bcel.Const.INVOKEVIRTUAL, mhRef, invokeNat));
        assertNull(helper.invoke(null, cp, org.apache.bcel.Const.INVOKEVIRTUAL, mhRef, intNat));

        // Exercise writeInvokeNoStaticInstruction offset guards when polyCast is non-null.
        jd.core.process.writer.visitor.SourceWriterVisitor visitor =
                new jd.core.process.writer.visitor.SourceWriterVisitor(
                        loader, new jd.core.printer.InstructionPrinter(new jd.core.printer.PlainTextPrinter()),
                        new jd.core.model.reference.ReferenceMap(), java.util.Set.of());
        java.lang.reflect.Field fClassFile = visitor.getClass().getDeclaredField("classFile");
        fClassFile.setAccessible(true);
        fClassFile.set(visitor, cf);
        java.lang.reflect.Field fConstants = visitor.getClass().getDeclaredField("constants");
        fConstants.setAccessible(true);
        fConstants.set(visitor, cp);
        java.lang.reflect.Field fLocalVars = visitor.getClass().getDeclaredField("localVariables");
        fLocalVars.setAccessible(true);
        fLocalVars.set(visitor, new jd.core.model.classfile.LocalVariables());
        java.lang.reflect.Field fFirst = visitor.getClass().getDeclaredField("firstOffset");
        fFirst.setAccessible(true);
        java.lang.reflect.Field fPrev = visitor.getClass().getDeclaredField("previousOffset");
        fPrev.setAccessible(true);
        java.lang.reflect.Field fLast = visitor.getClass().getDeclaredField("lastOffset");
        fLast.setAccessible(true);

        int vhNatIdx = cp.addConstantNameAndType(nameIdx, intDesc);
        int vhMrIdx = cp.addConstantMethodref(vhClass, vhNatIdx);
        var vhCall = new jd.core.model.instruction.bytecode.instruction.Invokevirtual(
                org.apache.bcel.Const.INVOKEVIRTUAL, 10, 1, vhMrIdx,
                new jd.core.model.instruction.bytecode.instruction.AConstNull(org.apache.bcel.Const.ACONST_NULL, 9, 1),
                java.util.List.of());
        Method writeInvoke = visitor.getClass().getDeclaredMethod(
                "writeInvokeNoStaticInstruction",
                jd.core.model.instruction.bytecode.instruction.InvokeNoStaticInstruction.class);
        writeInvoke.setAccessible(true);

        fFirst.setInt(visitor, 20);
        fPrev.setInt(visitor, 5);
        fLast.setInt(visitor, 30);
        writeInvoke.invoke(visitor, vhCall);

        fFirst.setInt(visitor, 0);
        fPrev.setInt(visitor, 5);
        fLast.setInt(visitor, 5);
        writeInvoke.invoke(visitor, vhCall);
    }

    /** ECJ drops an unused local: the result of the call is popped from the stack. */
    @Test
    public void testDiscardedPolymorphicResultKeepsItsReturnType() throws Exception {
        String source = """
                import java.lang.invoke.MethodHandle;

                public class Discarded {
                    public static void call(MethodHandle handle) throws Throwable {
                        int unused = (int) handle.invokeExact();
                    }
                }
                """;
        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve("Discarded.java");
        Files.writeString(src, source, StandardCharsets.UTF_8);
        StringWriter errors = new StringWriter();
        assertTrue(errors.toString(), BatchCompiler.compile(
                new String[] {"-17", "-proc:none", "-nowarn", "-d", dir.toString(), src.toString()},
                new PrintWriter(errors), new PrintWriter(errors), null));

        String out = decompile("Discarded", zip(dir));
        assertTrue(out, out.contains("Integer.valueOf((int)paramMethodHandle.invokeExact());"));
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
        return zip(dir);
    }

    private Loader zip(Path dir) throws IOException {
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
