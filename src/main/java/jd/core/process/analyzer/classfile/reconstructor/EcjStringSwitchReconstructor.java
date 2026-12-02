package jd.core.process.analyzer.classfile.reconstructor;

import java.util.List;

import jd.core.model.classfile.ClassFile;
import jd.core.model.classfile.LocalVariables;
import jd.core.model.classfile.Method;
import jd.core.model.instruction.bytecode.instruction.AStore;
import jd.core.model.instruction.bytecode.instruction.BranchInstruction;
import jd.core.model.instruction.bytecode.instruction.DupLoad;
import jd.core.model.instruction.bytecode.instruction.DupStore;
import jd.core.model.instruction.bytecode.instruction.Goto;
import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.bytecode.instruction.StringSwitch;
import jd.core.model.instruction.bytecode.instruction.Switch;
import jd.core.process.analyzer.util.EcjStringSwitchUtil;

/**
 * ECJ compiles a switch on strings as a switch on their hash codes, preceded by the copy of the string in a local
 * variable and followed by the tests of the strings, which jump to the code of their cases:
 *
 * <pre>
 * switch ((tmp = s).hashCode()) -&gt; test
 * test: if (tmp.equals("a")) goto case; goto default;
 * </pre>
 *
 * These instructions are replaced with a single switch on the string.
 */
public final class EcjStringSwitchReconstructor {

    private EcjStringSwitchReconstructor() {
    }

    public static void reconstruct(ClassFile classFile, Method method, List<Instruction> list) {
        for (int index = list.size() - 1; index > 0; index--) {
            if (list.get(index) instanceof Switch hashSwitch
                    && EcjStringSwitchUtil.hashedObject(classFile, hashSwitch.getKey()) instanceof DupLoad hashed) {
                replace(classFile, method.getLocalVariables(), list, index, hashed.getDupStore(), hashSwitch);
            }
        }
    }

    private static void replace(ClassFile classFile, LocalVariables localVariables, List<Instruction> list, int index,
            DupStore dupStore, Switch hashSwitch) {
        int defaultOffset = hashSwitch.getOffset() + hashSwitch.getDefaultOffset();
        List<Instruction> following = list.subList(index + 1, list.size());
        // The tests of the strings, followed by the jump to "default" for the last one of each hash code
        long length = following.stream().takeWhile(instruction -> EcjStringSwitchUtil.testedString(classFile, instruction) != -1
                || instruction instanceof Goto jump && jump.getJumpOffset() == defaultOffset).count();
        List<Instruction> tests = following.subList(0, (int) length);
        int[] keys = tests.stream().mapToInt(test -> EcjStringSwitchUtil.testedString(classFile, test))
                .filter(key -> key != -1).toArray();
        int[] offsets = tests.stream().filter(BranchInstruction.class::isInstance).filter(test -> !(test instanceof Goto))
                .mapToInt(test -> ((BranchInstruction) test).getJumpOffset() - hashSwitch.getOffset()).toArray();

        int start = list.indexOf(dupStore);
        // The string is copied right after being loaded
        AStore store = (AStore) list.get(start + 1);
        localVariables.removeLocalVariableWithIndexAndOffset(store.getIndex(), store.getOffset());

        StringSwitch stringSwitch = new StringSwitch(hashSwitch.getOffset(), hashSwitch.getLineNumber(),
                dupStore.getObjectref(), hashSwitch.getDefaultOffset(), offsets, keys);
        tests.clear();
        list.set(index, stringSwitch);
        list.subList(start, index).clear();
    }
}
