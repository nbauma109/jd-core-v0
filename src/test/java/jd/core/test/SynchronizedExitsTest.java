package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.function.BiFunction;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.apache.bcel.Const;
import org.apache.bcel.generic.ASTORE;
import org.apache.bcel.generic.ClassGen;
import org.apache.bcel.generic.ConstantPoolGen;
import org.apache.bcel.generic.IFNE;
import org.apache.bcel.generic.IINC;
import org.apache.bcel.generic.InstructionConst;
import org.apache.bcel.generic.InstructionFactory;
import org.apache.bcel.generic.InstructionHandle;
import org.apache.bcel.generic.InstructionList;
import org.apache.bcel.generic.JSR;
import org.apache.bcel.generic.MethodGen;
import org.apache.bcel.generic.RET;
import org.apache.bcel.generic.Type;
import org.apache.commons.io.IOUtils;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Test;

/** 'synchronized' blocks left by a 'throw' or by a nested 'return' used to be decompiled into byte code or lost. */
public class SynchronizedExitsTest extends AbstractTestCase {

    @Test
    public void testJavac() throws IOException {
        assertDecompiles("/synchronized-exits-javac17.jar", "SynchronizedExitsJavac17.txt");
    }

    @Test
    public void testEcj() throws IOException {
        assertDecompiles("/synchronized-exits-ecj17.jar", "SynchronizedExitsEcj17.txt");
    }

    /**
     * A block calling a subroutine to release the monitor, whose body ends with a 'throw', is not reconstructed: it must
     * not be taken for the block of ECJ, which would write the subroutine as Java.
     */
    @Test
    public void testSubroutine() throws IOException {
        String output = decompileOldSynchronized("SynchronizedSubroutine", (code, factory) -> {
            InstructionHandle body = code.append(InstructionConst.ILOAD_1);
            IFNE test = new IFNE(null);
            code.append(test);
            JSR call = new JSR(null);
            code.append(call);
            code.append(InstructionConst.RETURN);
            test.setTarget(code.append(factory.createNew("java.lang.IllegalStateException")));
            code.append(InstructionConst.DUP);
            code.append(factory.createInvoke("java.lang.IllegalStateException", "<init>", Type.VOID, Type.NO_ARGS,
                    Const.INVOKESPECIAL));
            InstructionHandle end = code.append(InstructionConst.ATHROW);
            InstructionHandle handler = appendHandler(code);
            call.setTarget(code.append(new ASTORE(3)));
            code.append(InstructionConst.ALOAD_2);
            code.append(InstructionConst.MONITOREXIT);
            code.append(new RET(3));
            return new InstructionHandle[] { body, end, handler };
        });
        assertTrue(output, output.contains("// Byte code:"));
    }

    /** The old compilers protect the body of a block only, not its handler. */
    @Test
    public void testUnprotectedHandler() throws IOException {
        String output = decompileOldSynchronized("SynchronizedReturn", (code, factory) -> {
            InstructionHandle body = code.append(new IINC(1, 1));
            InstructionHandle end = code.append(InstructionConst.ALOAD_2);
            code.append(InstructionConst.MONITOREXIT);
            code.append(InstructionConst.RETURN);
            return new InstructionHandle[] { body, end, appendHandler(code) };
        });
        assertTrue(output, output.contains("synchronized (lock)"));
        assertTrue(output, output.contains("k++;"));
    }

    private static InstructionHandle appendHandler(InstructionList code) {
        InstructionHandle handler = code.append(InstructionConst.ALOAD_2);
        code.append(InstructionConst.MONITOREXIT);
        code.append(InstructionConst.ATHROW);
        return handler;
    }

    /** Decompiles a method "leave(Object lock, int k)" holding the monitor of "lock" in its third variable. */
    private String decompileOldSynchronized(String name,
            BiFunction<InstructionList, InstructionFactory, InstructionHandle[]> block) throws IOException {
        ClassGen type = new ClassGen(name, "java.lang.Object", name + ".java", Const.ACC_PUBLIC, null);
        type.setMajor(Const.MAJOR_1_1);
        type.setMinor(Const.MINOR_1_1);
        ConstantPoolGen constants = type.getConstantPool();
        InstructionList code = new InstructionList();
        code.append(InstructionConst.ALOAD_0);
        code.append(InstructionConst.DUP);
        code.append(InstructionConst.ASTORE_2);
        code.append(InstructionConst.MONITORENTER);
        InstructionHandle[] range = block.apply(code, new InstructionFactory(type, constants));
        MethodGen method = new MethodGen(Const.ACC_PUBLIC | Const.ACC_STATIC, Type.VOID,
                new Type[] { Type.OBJECT, Type.INT }, new String[] { "lock", "k" }, "leave", name, code, constants);
        method.addExceptionHandler(range[0], range[1], range[2], null);
        method.setMaxStack();
        method.setMaxLocals();
        type.addMethod(method.getMethod());

        ByteArrayOutputStream jar = new ByteArrayOutputStream();
        try (ZipOutputStream out = new ZipOutputStream(jar)) {
            out.putNextEntry(new ZipEntry(name + ".class"));
            out.write(type.getJavaClass().getBytes());
        }
        return decompile(name, new ZipLoader(new ByteArrayInputStream(jar.toByteArray())), "17");
    }

    private void assertDecompiles(String jar, String expected) throws IOException {
        try (InputStream in = getClass().getResourceAsStream(jar)) {
            String output = decompile("jd/core/test/fallbacks/SynchronizedExits", new ZipLoader(in), "17");
            assertEquals(IOUtils.toString(getClass().getResource(expected), StandardCharsets.UTF_8), output);
        }
    }
}
