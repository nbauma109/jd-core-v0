package jd.core.process.analyzer.classfile.reconstructor;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

import org.apache.bcel.classfile.CodeException;

import jd.core.model.classfile.ClassFile;
import jd.core.model.classfile.Method;
import jd.core.model.instruction.bytecode.instruction.ALoad;
import jd.core.model.instruction.bytecode.instruction.AStore;
import jd.core.model.instruction.bytecode.instruction.BranchInstruction;
import jd.core.model.instruction.bytecode.instruction.DupLoad;
import jd.core.model.instruction.bytecode.instruction.DupStore;
import jd.core.model.instruction.bytecode.instruction.Goto;
import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.bytecode.instruction.StringSwitch;
import jd.core.model.instruction.bytecode.instruction.Switch;
import jd.core.process.analyzer.util.EcjStringSwitchUtil;
import jd.core.process.analyzer.util.LocalSlotUsageUtil;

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
        for (int index = list.size() - 1; index > 1; index--) {
            if (list.get(index) instanceof Switch hashSwitch
                    && EcjStringSwitchUtil.hashedObject(classFile, hashSwitch.getKey()) instanceof DupLoad hashed
                    && list.get(index - 1) instanceof AStore store) {
                List<Instruction> tests = EcjStringSwitchUtil.dispatch(classFile, list, index, store.getIndex());
                if (!tests.isEmpty() && !isCopyUsed(method, hashSwitch, store, tests)) {
                    List<Instruction> following = list.subList(index + 1 + tests.size(), list.size());
                    method.getLocalVariables().removeCopyLocalVariable(classFile, store, nextStore(following, store.getIndex()));
                    replace(classFile, list, index, hashed.getDupStore(), store, tests);
                }
            }
        }
    }

    /**
     * @return true if the code run after the tests, or by a handler of the exceptions of the dispatch, reads the string
     *         copied by the switch, which is then needed
     */
    private static boolean isCopyUsed(Method method, Switch hashSwitch, AStore store, List<Instruction> tests) {
        CodeException[] handlers = Objects.requireNonNullElse(method.getCodeExceptions(), new CodeException[0]);
        int dispatchEnd = tests.get(tests.size() - 1).getOffset();
        IntStream cases = tests.stream().filter(test -> !(test instanceof Goto))
                .mapToInt(test -> ((BranchInstruction) test).getJumpOffset());
        IntStream others = IntStream.concat(IntStream.of(hashSwitch.getOffset() + hashSwitch.getDefaultOffset()),
                Arrays.stream(handlers)
                        .filter(handler -> handler.getStartPC() <= dispatchEnd && handler.getEndPC() > store.getOffset())
                        .mapToInt(CodeException::getHandlerPC));
        return LocalSlotUsageUtil.isReadBeforeStored(method.getCode(), handlers,
                IntStream.concat(cases, others).toArray(), store.getIndex());
    }

    private static AStore nextStore(List<Instruction> following, int variableIndex) {
        return following.stream()
                .filter(instruction -> instruction instanceof AStore store && store.getIndex() == variableIndex)
                .map(AStore.class::cast).findFirst().orElse(null);
    }

    private static void replace(ClassFile classFile, List<Instruction> list, int index,
            DupStore dupStore, AStore store, List<Instruction> tests) {
        Switch hashSwitch = (Switch) list.get(index);
        int[] keys = tests.stream().mapToInt(test -> EcjStringSwitchUtil.testedString(classFile, test, store.getIndex()))
                .filter(key -> key != -1).toArray();
        int[] offsets = tests.stream().filter(test -> !(test instanceof Goto))
                .mapToInt(test -> ((BranchInstruction) test).getJumpOffset() - hashSwitch.getOffset()).toArray();

        StringSwitch stringSwitch = new StringSwitch(hashSwitch.getOffset(), hashSwitch.getLineNumber(),
                dupStore.getObjectref(), hashSwitch.getDefaultOffset(), offsets, keys);
        tests.clear();
        list.set(index, stringSwitch);
        list.subList(list.indexOf(dupStore), index).clear();
    }
}
