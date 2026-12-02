package jd.core.process.analyzer.util;

import java.util.List;
import java.util.stream.IntStream;

import org.apache.bcel.classfile.ConstantCP;
import org.apache.bcel.classfile.ConstantNameAndType;
import org.apache.bcel.classfile.ConstantString;

import jd.core.model.classfile.ClassFile;
import jd.core.model.classfile.ConstantPool;
import jd.core.model.instruction.bytecode.ByteCodeConstants;
import jd.core.model.instruction.bytecode.instruction.ALoad;
import jd.core.model.instruction.bytecode.instruction.BranchInstruction;
import jd.core.model.instruction.bytecode.instruction.Goto;
import jd.core.model.instruction.bytecode.instruction.IfInstruction;
import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.bytecode.instruction.Invokevirtual;
import jd.core.model.instruction.bytecode.instruction.Ldc;
import jd.core.model.instruction.bytecode.instruction.LookupSwitch;
import jd.core.model.instruction.bytecode.instruction.TableSwitch;
import jd.core.model.instruction.bytecode.instruction.Switch;

/** The instructions of the switches on strings compiled by ECJ. */
public final class EcjStringSwitchUtil {

    private EcjStringSwitchUtil() {
    }

    /** @return the object whose hash code is given by the instruction, null if it does not give a string hash code */
    public static Instruction hashedObject(ClassFile classFile, Instruction instruction) {
        return instruction instanceof Invokevirtual invoke && "java/lang/String.hashCode()I".equals(describe(classFile, invoke))
                ? invoke.getObjectref() : null;
    }

    /**
     * @return the index of the string constant the instruction jumps for, if it compares the string in the local variable
     *         to it, -1 otherwise
     */
    public static int testedString(ClassFile classFile, Instruction instruction, int variableIndex) {
        return instruction instanceof IfInstruction test && test.getCmp() == ByteCodeConstants.CMP_NE
                && test.getValue() instanceof Invokevirtual invoke
                && "java/lang/String.equals(Ljava/lang/Object;)Z".equals(describe(classFile, invoke))
                && invoke.getObjectref() instanceof ALoad load && load.getIndex() == variableIndex
                && invoke.getArgs().get(0) instanceof Ldc ldc
                && classFile.getConstantPool().getConstantValue(ldc.getIndex()) instanceof ConstantString ? ldc.getIndex() : -1;
    }

    /**
     * @return the instructions following the switch on the hash code of the string in the variable, which test the
     *         strings and jump to the cases: they end where the first case starts
     */
    public static List<Instruction> dispatch(ClassFile classFile, List<Instruction> list, int switchIndex, int variableIndex) {
        int defaultOffset = list.get(switchIndex).getOffset() + ((Switch) list.get(switchIndex)).getDefaultOffset();
        List<Instruction> following = list.subList(switchIndex + 1, list.size());
        int firstCase = Integer.MAX_VALUE;
        int length = 0;

        while (length < following.size() && following.get(length).getOffset() < firstCase
                && (testedString(classFile, following.get(length), variableIndex) != -1
                    || following.get(length) instanceof Goto jump && jump.getJumpOffset() == defaultOffset)) {
            if (testedString(classFile, following.get(length), variableIndex) != -1) {
                firstCase = Math.min(firstCase, ((BranchInstruction) following.get(length)).getJumpOffset());
            }
            length++;
        }

        List<Instruction> dispatch = list.subList(switchIndex + 1, switchIndex + 1 + length);
        // The tests of the strings of each hash code end with the jump to "default"
        Switch hashSwitch = (Switch) list.get(switchIndex);
        long jumps = dispatch.stream().filter(Goto.class::isInstance).count();
        boolean complete = jumps == hashSwitch.getOffsets().length && dispatch.stream()
                .filter(test -> testedString(classFile, test, variableIndex) != -1)
                .allMatch(test -> hashOfTest(hashSwitch, test) == literalHash(classFile, test));
        return complete ? dispatch : List.of();
    }

    /** @return the hash code of the string constant tested by the instruction */
    private static int literalHash(ClassFile classFile, Instruction test) {
        ConstantPool constants = classFile.getConstantPool();
        Ldc ldc = (Ldc) ((Invokevirtual) ((IfInstruction) test).getValue()).getArgs().get(0);
        return constants.getConstantUtf8(((ConstantString) constants.getConstantValue(ldc.getIndex())).getStringIndex())
                .hashCode();
    }

    /** @return the hash code of the case of the switch leading to the instruction */
    private static int hashOfTest(Switch hashSwitch, Instruction test) {
        int[] offsets = hashSwitch.getOffsets();
        int block = IntStream.range(0, offsets.length)
                .filter(i -> hashSwitch.getOffset() + offsets[i] <= test.getOffset())
                .reduce((first, second) -> offsets[second] > offsets[first] ? second : first).orElse(0);
        return hashSwitch instanceof LookupSwitch lookup ? lookup.getKey(block) : ((TableSwitch) hashSwitch).getLow() + block;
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
