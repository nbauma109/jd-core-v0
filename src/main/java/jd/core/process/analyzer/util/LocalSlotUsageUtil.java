package jd.core.process.analyzer.util;

import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.Deque;

import org.apache.bcel.classfile.CodeException;
import org.apache.bcel.generic.ALOAD;
import org.apache.bcel.generic.ASTORE;
import org.apache.bcel.generic.ATHROW;
import org.apache.bcel.generic.BranchInstruction;
import org.apache.bcel.generic.GotoInstruction;
import org.apache.bcel.generic.Instruction;
import org.apache.bcel.generic.InstructionHandle;
import org.apache.bcel.generic.InstructionList;
import org.apache.bcel.generic.ReturnInstruction;
import org.apache.bcel.generic.Select;
import org.apache.bcel.generic.StoreInstruction;
import org.apache.commons.lang3.ArrayUtils;

/** Follows the execution paths of the byte code of a method to tell how a local variable slot is used. */
public final class LocalSlotUsageUtil {

    private LocalSlotUsageUtil() {
    }

    /**
     * @param starts
     *            the offsets of the instructions where the paths start
     * @return true if one of the paths, exception handlers included, reads the reference held by the slot before storing
     *         another value in it
     */
    public static boolean isReadBeforeStored(byte[] code, CodeException[] handlers, int[] starts, int slot) {
        InstructionList instructions = new InstructionList(code);
        Deque<Integer> pending = new ArrayDeque<>();
        for (int start : starts) {
            pending.push(start);
        }
        BitSet visited = new BitSet(code.length);
        while (!pending.isEmpty()) {
            int offset = pending.pop();
            if (visited.get(offset)) {
                continue;
            }
            visited.set(offset);
            InstructionHandle handle = instructions.findHandle(offset);
            Instruction instruction = handle.getInstruction();
            if (instruction instanceof ALOAD load && load.getIndex() == slot) {
                return true;
            }
            if (!(instruction instanceof StoreInstruction store) || store.getIndex() != slot) {
                pushSuccessors(handle, handlers, pending);
            }
        }
        return false;
    }

    /**
     * @return true if a read of the reference held by the slot is reached both by the store at the given offset and by
     *         another store: the two stores then assign the same variable, instead of reusing its slot
     */
    public static boolean sharesAReadWithAnotherStore(byte[] code, CodeException[] handlers, int storeOffset,
            int slot) {
        InstructionList instructions = new InstructionList(code);
        BitSet reads = readsReachedFrom(instructions.findHandle(storeOffset), instructions, handlers, slot);
        for (InstructionHandle handle : instructions) {
            if (handle.getPosition() != storeOffset && handle.getInstruction() instanceof ASTORE store
                    && store.getIndex() == slot
                    && reads.intersects(readsReachedFrom(handle, instructions, handlers, slot))) {
                return true;
            }
        }
        return false;
    }

    private static BitSet readsReachedFrom(InstructionHandle store, InstructionList instructions,
            CodeException[] handlers, int slot) {
        Deque<InstructionHandle> pending = new ArrayDeque<>();
        pending.push(store.getNext());
        BitSet visited = new BitSet();
        BitSet reads = new BitSet();
        while (!pending.isEmpty()) {
            InstructionHandle handle = pending.pop();
            int offset = handle.getPosition();
            if (visited.get(offset)) {
                continue;
            }
            visited.set(offset);
            Instruction instruction = handle.getInstruction();
            if (instruction instanceof ALOAD load && load.getIndex() == slot) {
                reads.set(offset);
            }
            if (!(instruction instanceof StoreInstruction other) || other.getIndex() != slot) {
                Deque<Integer> successors = new ArrayDeque<>();
                pushSuccessors(handle, handlers, successors);
                successors.forEach(successor -> pending.push(instructions.findHandle(successor)));
            }
        }
        return reads;
    }

    private static void pushSuccessors(InstructionHandle handle, CodeException[] handlers, Deque<Integer> pending) {
        Instruction instruction = handle.getInstruction();
        if (instruction instanceof BranchInstruction branch) {
            pending.push(branch.getTarget().getPosition());
        }
        if (instruction instanceof Select select) {
            for (InstructionHandle target : select.getTargets()) {
                pending.push(target.getPosition());
            }
        }
        if (!(instruction instanceof GotoInstruction || instruction instanceof Select
                || instruction instanceof ReturnInstruction || instruction instanceof ATHROW)) {
            pending.push(handle.getNext().getPosition());
        }
        int offset = handle.getPosition();
        for (CodeException handler : ArrayUtils.nullToEmpty(handlers, CodeException[].class)) {
            if (handler.getStartPC() <= offset && offset < handler.getEndPC()) {
                pending.push(handler.getHandlerPC());
            }
        }
    }
}
