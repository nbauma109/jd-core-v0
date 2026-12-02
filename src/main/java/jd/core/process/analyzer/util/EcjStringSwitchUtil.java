package jd.core.process.analyzer.util;

import org.apache.bcel.classfile.ConstantCP;
import org.apache.bcel.classfile.ConstantNameAndType;

import jd.core.model.classfile.ClassFile;
import jd.core.model.classfile.ConstantPool;
import jd.core.model.instruction.bytecode.instruction.IfInstruction;
import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.bytecode.instruction.Invokevirtual;
import jd.core.model.instruction.bytecode.instruction.Ldc;

/** The instructions of the switches on strings compiled by ECJ. */
public final class EcjStringSwitchUtil {

    private EcjStringSwitchUtil() {
    }

    /** @return the object whose hash code is given by the instruction, null if it does not give a string hash code */
    public static Instruction hashedObject(ClassFile classFile, Instruction instruction) {
        return instruction instanceof Invokevirtual invoke && "java/lang/String.hashCode()I".equals(describe(classFile, invoke))
                ? invoke.getObjectref() : null;
    }

    /** @return the index of the string constant the instruction jumps for, if it compares a string to it, -1 otherwise */
    public static int testedString(ClassFile classFile, Instruction instruction) {
        return instruction instanceof IfInstruction test && test.getValue() instanceof Invokevirtual invoke
                && "java/lang/String.equals(Ljava/lang/Object;)Z".equals(describe(classFile, invoke))
                && invoke.getArgs().get(0) instanceof Ldc ldc ? ldc.getIndex() : -1;
    }

    /** @return the class, the name and the descriptor of the method called */
    private static String describe(ClassFile classFile, Invokevirtual invoke) {
        ConstantPool constants = classFile.getConstantPool();
        ConstantCP method = constants.getConstantMethodref(invoke.getIndex());
        ConstantNameAndType nameAndType = constants.getConstantNameAndType(method.getNameAndTypeIndex());
        return constants.getConstantClassName(method.getClassIndex()) + "."
                + constants.getConstantUtf8(nameAndType.getNameIndex())
                + constants.getConstantUtf8(nameAndType.getSignatureIndex());
    }
}
