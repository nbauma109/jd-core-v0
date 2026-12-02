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
import jd.core.process.analyzer.classfile.visitor.SearchInstructionByTypeVisitor;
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

    /** The result of a scan which meets a read of the copied string */
    private static final int READ = -1;

    private EcjStringSwitchReconstructor() {
    }

    public static void reconstruct(ClassFile classFile, Method method, List<Instruction> list) {
        for (int index = list.size() - 1; index > 1; index--) {
            if (list.get(index) instanceof Switch hashSwitch
                    && EcjStringSwitchUtil.hashedObject(classFile, hashSwitch.getKey()) instanceof DupLoad hashed
                    && list.get(index - 1) instanceof AStore store) {
                List<Instruction> tests = EcjStringSwitchUtil.dispatch(classFile, list, index, store.getIndex());
                if (!tests.isEmpty()) {
                    List<Instruction> following = list.subList(index + 1 + tests.size(), list.size());
                    CodeException[] handlers = Objects.requireNonNullElse(method.getCodeExceptions(), new CodeException[0]);
                    if (!isUsed(list, list.subList(index, list.size()), 1 + tests.size(), handlers, store.getIndex())
                            && !isUsed(list, loopBeforeCopy(list, index), 0, handlers, store.getIndex())) {
                        method.getLocalVariables().removeCopyLocalVariable(classFile, store, nextStore(following, store.getIndex()));
                        replace(classFile, list, index, hashed.getDupStore(), store, tests);
                    }
                }
            }
        }
    }

    /**
     * @param code
     *            a part of the list reached while the copy of the string is alive
     * @return true if this code, or a handler of the exceptions it throws before another variable takes the place of the
     *         copy, reads the string copied by the switch, which is then needed
     */
    private static boolean isUsed(List<Instruction> list, List<Instruction> code, int first, CodeException[] handlers,
            int variableIndex) {
        int end = scan(code, first, variableIndex);
        if (end == READ || end == code.size()) {
            return end == READ;
        }
        int start = code.get(0).getOffset();
        int overwrite = code.get(end).getOffset();
        return Arrays.stream(handlers)
                .filter(handler -> handler.getStartPC() <= overwrite && handler.getEndPC() > start)
                .anyMatch(handler -> scan(from(list, handler.getHandlerPC()), 0, variableIndex) == READ);
    }

    /**
     * @return {@link #READ} if the code reads the copied string, otherwise the position of the store which overwrites it,
     *         or the size of the code if there is none
     */
    private static int scan(List<Instruction> code, int first, int variableIndex) {
        SearchInstructionByTypeVisitor<ALoad> visitor = new SearchInstructionByTypeVisitor<>(ALoad.class,
                load -> load.getIndex() == variableIndex);
        for (int index = first; index < code.size(); index++) {
            Instruction instruction = code.get(index);
            // The value of a store may read the string before overwriting it
            if (visitor.visit(instruction) != null) {
                return READ;
            }
            if (instruction instanceof AStore store && store.getIndex() == variableIndex
                    && !isSkipped(code.subList(0, index), store.getOffset())) {
                return index;
            }
        }
        return code.size();
    }

    /**
     * @return the code of a loop containing the switch which its next iteration runs before reaching the switch again,
     *         while the copy of the string is alive
     */
    private static List<Instruction> loopBeforeCopy(List<Instruction> list, int index) {
        int loopStart = list.subList(index, list.size()).stream().flatMapToInt(EcjStringSwitchReconstructor::targets)
                .min().orElse(Integer.MAX_VALUE);
        // The instruction before the switch is the copy of the string
        return from(list.subList(0, index - 1), loopStart);
    }

    private static List<Instruction> from(List<Instruction> list, int offset) {
        return list.stream().dropWhile(instruction -> instruction.getOffset() < offset).toList();
    }

    /** @return true if a jump of the preceding code goes past an offset */
    private static boolean isSkipped(List<Instruction> preceding, int offset) {
        return preceding.stream().flatMapToInt(EcjStringSwitchReconstructor::targets).anyMatch(target -> target > offset);
    }

    private static IntStream targets(Instruction instruction) {
        if (instruction instanceof BranchInstruction branch) {
            return IntStream.of(branch.getJumpOffset());
        }
        if (instruction instanceof Switch jumps) {
            return IntStream.concat(IntStream.of(jumps.getDefaultOffset()), Arrays.stream(jumps.getOffsets()))
                    .map(distance -> jumps.getOffset() + distance);
        }
        return IntStream.empty();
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
