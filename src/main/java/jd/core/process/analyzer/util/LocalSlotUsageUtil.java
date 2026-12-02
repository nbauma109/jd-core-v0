package jd.core.process.analyzer.util;

import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.Deque;

import org.apache.bcel.classfile.CodeException;
import org.apache.bcel.generic.ALOAD;
import org.apache.bcel.generic.ATHROW;
import org.apache.bcel.generic.BranchInstruction;
import org.apache.bcel.generic.GotoInstruction;
import org.apache.bcel.generic.Instruction;
import org.apache.bcel.generic.InstructionHandle;
import org.apache.bcel.generic.InstructionList;
import org.apache.bcel.generic.ReturnInstruction;
import org.apache.bcel.generic.Select;
import org.apache.bcel.generic.StoreInstruction;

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
        for (CodeException handler : handlers) {
            if (handler.getStartPC() <= offset && offset < handler.getEndPC()) {
                pending.push(handler.getHandlerPC());
            }
        }
    }
}
