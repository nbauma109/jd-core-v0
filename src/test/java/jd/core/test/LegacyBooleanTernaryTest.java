package jd.core.test;

import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.apache.bcel.Const;
import org.apache.bcel.generic.ClassGen;
import org.apache.bcel.generic.ConstantPoolGen;
import org.apache.bcel.generic.GOTO;
import org.apache.bcel.generic.IFEQ;
import org.apache.bcel.generic.IFNONNULL;
import org.apache.bcel.generic.InstructionConst;
import org.apache.bcel.generic.InstructionFactory;
import org.apache.bcel.generic.InstructionHandle;
import org.apache.bcel.generic.InstructionList;
import org.apache.bcel.generic.MethodGen;
import org.apache.bcel.generic.ObjectType;
import org.apache.bcel.generic.PUSH;
import org.apache.bcel.generic.Type;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Test;

/** A boolean value and the 0/1 result of a comparison merge before the if, as in javac 1.3. */
public class LegacyBooleanTernaryTest extends AbstractTestCase {
    @Test
    public void mergesBooleanCallWithComparison() throws Exception {
        ClassGen generated = new ClassGen("LegacyBoolean", "java.lang.Object", "LegacyBoolean.java",
                Const.ACC_PUBLIC | Const.ACC_SUPER, null);
        generated.setMajor(Const.MAJOR_1_3);
        generated.setMinor(0);
        var constants = generated.getConstantPool();
        InstructionFactory factory = new InstructionFactory(generated);
        InstructionList code = new InstructionList();
        InstructionHandle start = print(code, factory, constants, "start");
        InstructionHandle condition = code.append(InstructionConst.ALOAD_0);
        IFNONNULL other = new IFNONNULL(null);
        code.append(other);
        code.append(InstructionConst.ALOAD_0);
        code.append(InstructionConst.ALOAD_1);
        code.append(factory.createInvoke("java.lang.String", "equals", Type.BOOLEAN,
                new Type[] {Type.OBJECT}, Const.INVOKEVIRTUAL));
        GOTO join = new GOTO(null);
        code.append(join);
        other.setTarget(code.append(InstructionConst.ALOAD_1));
        IFNONNULL notNull = new IFNONNULL(null);
        code.append(notNull);
        code.append(InstructionConst.ICONST_1);
        GOTO join2 = new GOTO(null);
        code.append(join2);
        notNull.setTarget(code.append(InstructionConst.ICONST_0));
        IFEQ otherwise = new IFEQ(null);
        InstructionHandle merged = code.append(otherwise);
        join.setTarget(merged);
        join2.setTarget(merged);
        InstructionHandle yes = print(code, factory, constants, "a");
        GOTO done = new GOTO(null);
        code.append(done);
        InstructionHandle no = print(code, factory, constants, "b");
        otherwise.setTarget(no);
        InstructionHandle end = print(code, factory, constants, "end");
        done.setTarget(end);
        code.append(InstructionConst.RETURN);
        MethodGen method = new MethodGen(Const.ACC_PUBLIC | Const.ACC_STATIC, Type.VOID,
                new Type[] {Type.STRING, Type.STRING}, new String[] {"s1", "s2"}, "run", "LegacyBoolean", code, constants);
        method.addLineNumber(start, 1);
        method.addLineNumber(condition, 2);
        method.addLineNumber(yes, 3);
        method.addLineNumber(no, 5);
        method.addLineNumber(end, 6);
        method.setMaxStack();
        method.setMaxLocals();
        generated.addMethod(method.getMethod());
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("LegacyBoolean.class"));
            zip.write(generated.getJavaClass().getBytes());
        }
        String output = decompile("LegacyBoolean", new ZipLoader(new ByteArrayInputStream(bytes.toByteArray())));
        assertTrue(output, output.contains("s1.equals(s2) : s2 == null"));
    }

    private static InstructionHandle print(InstructionList code, InstructionFactory factory,
            ConstantPoolGen constants, String message) {
        InstructionHandle first = code.append(factory.createFieldAccess("java.lang.System", "out",
                new ObjectType("java.io.PrintStream"), Const.GETSTATIC));
        code.append(new PUSH(constants, message));
        code.append(factory.createInvoke("java.io.PrintStream", "println", Type.VOID,
                new Type[] {Type.STRING}, Const.INVOKEVIRTUAL));
        return first;
    }
}
