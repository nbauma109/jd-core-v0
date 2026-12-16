/*******************************************************************************
 * Copyright (C) 2007-2019 Emmanuel Dupuy GPLv3
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package jd.core.process.analyzer.instruction.bytecode.factory;

import org.apache.bcel.Const;

import java.util.Deque;
import java.util.List;
import java.util.stream.IntStream;

import static jd.core.model.instruction.bytecode.ByteCodeConstants.ARRAYLOAD;
import static jd.core.model.instruction.bytecode.ByteCodeConstants.ASSIGNMENT;
import static jd.core.model.instruction.bytecode.ByteCodeConstants.DCONST;
import static jd.core.model.instruction.bytecode.ByteCodeConstants.DUPLOAD;
import static jd.core.model.instruction.bytecode.ByteCodeConstants.EXCEPTIONLOAD;
import static jd.core.model.instruction.bytecode.ByteCodeConstants.ICONST;
import static jd.core.model.instruction.bytecode.ByteCodeConstants.INVOKENEW;
import static jd.core.model.instruction.bytecode.ByteCodeConstants.LOAD;
import static jd.core.model.instruction.bytecode.ByteCodeConstants.OUTERTHIS;
import static jd.core.model.instruction.bytecode.ByteCodeConstants.POSTINC;
import static org.apache.bcel.Const.ACONST_NULL;
import static org.apache.bcel.Const.ARRAYLENGTH;
import static org.apache.bcel.Const.CHECKCAST;
import static org.apache.bcel.Const.DCMPG;
import static org.apache.bcel.Const.DUP;
import static org.apache.bcel.Const.GETFIELD;
import static org.apache.bcel.Const.GETSTATIC;
import static org.apache.bcel.Const.IASTORE;
import static org.apache.bcel.Const.INSTANCEOF;
import static org.apache.bcel.Const.INVOKEVIRTUAL;
import static org.apache.bcel.Const.MULTIANEWARRAY;
import static org.apache.bcel.Const.NEW;
import static org.apache.bcel.Const.SALOAD;
import static org.apache.bcel.Const.SASTORE;
import static org.apache.bcel.Const.WIDE;

import jd.core.model.classfile.ClassFile;
import jd.core.model.classfile.Method;
import jd.core.model.instruction.bytecode.ByteCodeConstants;
import jd.core.model.instruction.bytecode.instruction.AStore;
import jd.core.model.instruction.bytecode.instruction.DupLoad;
import jd.core.model.instruction.bytecode.instruction.BranchInstruction;
import jd.core.model.instruction.bytecode.instruction.Goto;
import jd.core.model.instruction.bytecode.instruction.PatternSwitchSelector;
import jd.core.model.instruction.bytecode.instruction.Switch;
import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.bytecode.instruction.TernaryOpStore;
import jd.core.process.analyzer.instruction.bytecode.util.ByteCodeUtil;
import jd.core.process.analyzer.util.EcjStringSwitchUtil;

public class GotoFactory implements InstructionFactory
{
    @Override
    public int create(
            ClassFile classFile, Method method, List<Instruction> list,
            List<Instruction> listForAnalyze,
            Deque<Instruction> stack, byte[] code, int offset,
            int lineNumber, boolean[] jumps)
    {
        final int opcode = code[offset] & 255;
        final int value  =
            (short)((code[offset+1] & 255) << 8 | code[offset+2] & 255);

        // Only a switch expression whose value is stored or returned can be reconstructed
        boolean assignsOrReturns = isStoreOrReturn(code, offset + value);

        if (yieldsUnderOtherValues(classFile, list, stack, code, offset, offset + value)) {
            // Left on the stack, the value of this case would hide the ones computed before the switch from the
            // instructions following it
            // The last value stays there, even when a branch throwing follows
            if (!isFollowedByThrowingBranchOnly(code, offset, value)) {
                stack.pop();
            }
        } else if (!stack.isEmpty() && !list.isEmpty()
                && !isComputedBeforeSwitch(list, stack.peek())
                && !(assignsOrReturns && startsSwitchBranch(list, offset + 3)
                        && isFollowedByThrowingBranchOnly(code, offset, value))) {
            TernaryOpStore tos = generateTernaryOpStore(
                classFile, list, stack, code, offset, value, assignsOrReturns);
            if (tos != null) {
                list.add(tos);
                listForAnalyze.add(tos);
            }
        }

        list.add(new Goto(opcode, offset, lineNumber, value));

        return Const.getNoOfOperands(opcode);
    }

    /**
     * Javac lays out "default -> throw ..." as the last block of a switch expression: nothing falls through to the end of
     * the switch, so the value pushed before the last jump is the one the following instructions consume.
     */
    private static boolean isFollowedByThrowingBranchOnly(byte[] code, int offset, int value)
    {
        int target = offset + value;
        int lastOpcode = Const.NOP;

        for (int pos = offset + 3; pos < target && pos < code.length; pos = followingOffset(code, pos))
        {
            lastOpcode = code[pos] & 255;

            if (isBranchTo(code, pos, target)) {
                return false;
            }
        }

        return lastOpcode == Const.ATHROW;
    }

    private static int followingOffset(byte[] code, int pos)
    {
        int next = ByteCodeUtil.nextInstructionOffset(code, pos);

        // For a wide instruction, the offset of its last byte is returned
        return (code[pos] & 255) == Const.WIDE ? next + 1 : next;
    }

    /**
     * @return true if the jump ends a branch of a switch expression which pushed its value above values computed
     * before the switch, and other branches give the value too. Only the switches whose branches all jump to their end,
     * without conditions, are handled.
     */
    private static boolean yieldsUnderOtherValues(ClassFile classFile, List<Instruction> list,
            Deque<Instruction> stack, byte[] code, int offset, int target)
    {
        for (Instruction instruction : list)
        {
            if (instruction instanceof Switch sw) {
                int[] branches = branchStarts(classFile, list, sw);
                if (IntStream.of(branches).anyMatch(o -> o == offset + 3)) {
                    // The value is the last thing the branch computed, above the ones computed before the switch
                    return stack.stream().anyMatch(v -> v.getOffset() < sw.getOffset())
                            && stack.peek().getOffset() > list.get(list.size() - 1).getOffset()
                            && onlyJumpsTo(code, IntStream.of(branches).min().orElse(offset), target);
                }
            }
        }
        return false;
    }

    /**
     * @return the offsets of the code of the cases of the switch: the targets of the tests of the strings for a switch
     *         on the hash codes of strings, built by ECJ
     */
    private static int[] branchStarts(ClassFile classFile, List<Instruction> list, Switch sw)
    {
        int index = list.indexOf(sw);
        IntStream cases = IntStream.of(sw.getOffsets()).map(o -> sw.getOffset() + o);

        if (index > 0 && list.get(index - 1) instanceof AStore store
                && EcjStringSwitchUtil.hashedObject(classFile, sw.getKey()) instanceof DupLoad) {
            List<Instruction> tests = EcjStringSwitchUtil.dispatch(classFile, list, index, store.getIndex());
            if (!tests.isEmpty()) {
                cases = tests.stream().filter(test -> !(test instanceof Goto))
                        .mapToInt(test -> ((BranchInstruction) test).getJumpOffset());
            }
        }

        return IntStream.concat(IntStream.of(sw.getOffset() + sw.getDefaultOffset()), cases).toArray();
    }

    /**
     * @return true if the value on the top of the stack is computed before a switch: nothing has been pushed since, so
     *         the jump does not follow the first value of a ternary operator
     */
    private static boolean isComputedBeforeSwitch(List<Instruction> list, Instruction value)
    {
        return list.stream()
                .anyMatch(instruction -> instruction instanceof Switch && value.getOffset() < instruction.getOffset());
    }

    private static boolean onlyJumpsTo(byte[] code, int start, int target)
    {
        for (int pos = start; pos < target && pos < code.length; pos = followingOffset(code, pos))
        {
            int opcode = code[pos] & 255;

            if (ByteCodeUtil.isIfInstruction(opcode, true)
                    || opcode == Const.GOTO && !isBranchTo(code, pos, target)) {
                return false;
            }
        }
        return true;
    }

    private static boolean startsSwitchBranch(List<Instruction> list, int branchOffset)
    {
        for (Instruction instruction : list)
        {
            if (instruction instanceof Switch sw
                    && (sw.getOffset() + sw.getDefaultOffset() == branchOffset
                        || IntStream.of(sw.getOffsets()).anyMatch(o -> sw.getOffset() + o == branchOffset))) {
                return true;
            }
        }
        return false;
    }

    private static boolean isStoreOrReturn(byte[] code, int pos)
    {
        int opcode = code[pos] & 255;
        if (opcode == Const.WIDE) {
            opcode = code[pos + 1] & 255;
        }
        return opcode >= Const.ISTORE && opcode <= Const.ASTORE_3
            || opcode >= Const.IRETURN && opcode <= Const.ARETURN;
    }

    private static boolean isBranchTo(byte[] code, int pos, int target)
    {
        int opcode = code[pos] & 255;

        if (opcode != Const.GOTO && !ByteCodeUtil.isIfInstruction(opcode, true)) {
            return false;
        }

        return pos + (short) ((code[pos + 1] & 255) << 8 | code[pos + 2] & 255) == target;
    }

    /** @return the instruction storing the first value of a ternary operator, null if the jump is not the one of such an operator */
    private static TernaryOpStore generateTernaryOpStore(
        ClassFile classFile, List<Instruction> list,
        Deque<Instruction> stack, byte[] code, int offset, int value, boolean assignsOrReturns)
    {
        int i = list.size();

        while (i-- > 0)
        {
            Instruction previousInstruction = list.get(i);

            if (previousInstruction instanceof Switch sw
                    && (assignsOrReturns || sw.getKey() instanceof PatternSwitchSelector
                        || startsSwitchBranch(List.of(sw), offset + 3)))
            {
                // The values left on the stack belong to the cases of a switch expression: the conditions preceding the
                // switch, whose case the jump ends, are not the ones of a ternary operator
                return null;
            }

            if (isStringDispatchTest(classFile, list, previousInstruction)) {
                // The jump ends the first case following the tests of the strings
                return null;
            }

            Switch active = activeSwitch(list);
            if (ByteCodeUtil.isIfInstruction(previousInstruction.getOpcode(), false)
                && !(active != null && skipsBackwardJump(code, (BranchInstruction) previousInstruction, active))
                && !endsSwitchBranch(list, (BranchInstruction) previousInstruction, offset, stack.peek()))
            {
                // Gestion de l'operateur ternaire
                return newTernaryOpStore(
                    code, offset, secondValueEnd(list, code, offset, offset+value), stack.pop());
            }
        }

        return null;
    }

    /**
     * @return the instruction storing the first value of a ternary operator, before the jump at the offset, the code of
     * the second value ending at the other offset
     */
    public static TernaryOpStore newTernaryOpStore(byte[] code, int offset, int secondValueEnd, Instruction firstValue)
    {
        return new TernaryOpStore(
            ByteCodeConstants.TERNARYOPSTORE, offset-1, firstValue.getLineNumber(), firstValue,
            search2ndValueOffset(code, offset, secondValueEnd));
    }

    /**
     * @return the end of the code giving the second value of a ternary operator: the target of the jump over this code,
     * or the jump to this target ending the branch of the switch holding the operator
     */
    private static int secondValueEnd(List<Instruction> list, byte[] code, int offset, int target)
    {
        int nextBranch = target;

        for (Instruction instruction : list)
        {
            if (instruction instanceof Switch sw) {
                nextBranch = IntStream.concat(IntStream.of(sw.getDefaultOffset()), IntStream.of(sw.getOffsets()))
                        .map(o -> sw.getOffset() + o).filter(o -> o > offset + 3).reduce(nextBranch, Math::min);
            }
        }

        // The branch ends with a jump of three bytes
        int jump = nextBranch - 3;
        return nextBranch < target && jump > offset && (code[jump] & 255) == Const.GOTO && isBranchTo(code, jump, target)
                ? jump : target;
    }

    /**
     * @return true if the jump ends a branch of a switch expression rather than the first value of a ternary operator:
     * in "case 0 -> a ? b : c", the condition preceding the jump following "c" does not jump over it.
     */
    private static boolean endsSwitchBranch(List<Instruction> list, BranchInstruction branch, int offset,
            Instruction value)
    {
        // The conditions preceding the last switch belong to no branch of it
        int lastSwitchOffset = list.stream().filter(Switch.class::isInstance).mapToInt(Instruction::getOffset)
                .max().orElse(Integer.MAX_VALUE);
        return branch.getJumpOffset() <= offset
            && lastSwitchOffset < branch.getOffset()
            && branch.getOffset() < value.getOffset();
    }

    /** @return true if the instruction tests a string of the last switch on the hash codes of strings, built by ECJ */
    private static boolean isStringDispatchTest(ClassFile classFile, List<Instruction> list, Instruction instruction)
    {
        int index = IntStream.range(0, list.size()).filter(i -> list.get(i) instanceof Switch).reduce((first, last) -> last)
                .orElse(0);
        return index > 0 && list.get(index - 1) instanceof AStore store
                && EcjStringSwitchUtil.hashedObject(classFile, ((Switch) list.get(index)).getKey()) instanceof DupLoad
                && EcjStringSwitchUtil.dispatch(classFile, list, index, store.getIndex()).contains(instruction);
    }

    /** The selector of the last switch on patterns, whose cases may be restarted. */
    private static Switch activeSwitch(List<Instruction> list)
    {
        Switch active = null;
        for (Instruction instruction : list)
        {
            if (instruction instanceof Switch sw && sw.getKey() instanceof PatternSwitchSelector) {
                active = sw;
            }
        }
        return active;
    }

    /**
     * A condition jumping to a block restarting the matching of a switch on patterns (set the index,
     * jump back), or jumping over such a block, is not the condition of a ternary operator.
     */
    private static boolean skipsBackwardJump(byte[] code, BranchInstruction branch, Switch active)
    {
        return isRestartBlock(code, branch.getJumpOffset(), active)
            || branch.getBranch() > 0 && isRestartBlock(code, branch.getOffset() + 3, active);
    }

    /** The block sets the variable holding the index the matching restarts from, then jumps back to the switch. */
    private static boolean isRestartBlock(byte[] code, int start, Switch active)
    {
        int restartVariable = ((PatternSwitchSelector) active.getKey()).getRestartIndexVariable();
        int pos = start;
        boolean setsRestartIndex = false;
        for (int i = 0; i < 3 && pos + 2 < code.length; i++)
        {
            int opcode = code[pos] & 255;
            if (opcode == Const.GOTO)
            {
                return setsRestartIndex
                    && pos + (short) ((code[pos + 1] & 255) << 8 | code[pos + 2] & 255) <= active.getOffset();
            }
            int stored = storedVariable(code, pos);
            if (stored >= 0)
            {
                setsRestartIndex = stored == restartVariable;
            }
            else if (!isConstantPush(opcode))
            {
                return false;
            }
            pos += instructionLength(opcode);
        }
        return false;
    }

    private static boolean isConstantPush(int opcode)
    {
        return opcode >= Const.ICONST_M1 && opcode <= Const.ICONST_5 || opcode == Const.BIPUSH;
    }

    /** @return the variable stored by the int store at the position, or -1 */
    private static int storedVariable(byte[] code, int pos)
    {
        int opcode = code[pos] & 255;
        if (opcode >= Const.ISTORE_0 && opcode <= Const.ISTORE_3)
        {
            return opcode - Const.ISTORE_0;
        }
        return opcode == Const.ISTORE ? code[pos + 1] & 255 : -1;
    }

    private static int instructionLength(int opcode)
    {
        return opcode == Const.BIPUSH || opcode == Const.ISTORE ? 2 : 1;
    }

    private static int search2ndValueOffset(
            byte[] code, int offset, int jumpOffset)
    {
        int result = offset;

        while (offset < jumpOffset)
        {
            int opcode = code[offset] & 255;
            // on retient l'offset de la derniere opération placant une
            // information sur la pile.
            if (opcode >= ACONST_NULL   && opcode <= SALOAD          // 1..53
             || opcode >= IASTORE       && opcode <= SASTORE         // 79..86
             || opcode >= DUP           && opcode <= DCMPG           // 89..152
             || opcode == GETSTATIC                                  // 178
             || opcode == GETFIELD                                   // 180
             || opcode >= INVOKEVIRTUAL && opcode <= Const.INVOKEDYNAMIC // 182..186
             || opcode >= NEW           && opcode <= ARRAYLENGTH     // 187..190
             || opcode >= CHECKCAST     && opcode <= INSTANCEOF      // 192..193
             || opcode >= WIDE          && opcode <= MULTIANEWARRAY  // 196..197
             || opcode >= ICONST        && opcode <= DCONST          // 256..259
             || opcode == DUPLOAD                                    // 263
             || opcode >= ASSIGNMENT    && opcode <= LOAD            // 265..268
             || opcode >= EXCEPTIONLOAD && opcode <= ARRAYLOAD       // 270..271
             || opcode >= INVOKENEW     && opcode <= POSTINC         // 274..278
             || opcode == OUTERTHIS                                  // 285
            )
            {
                if (opcode == Const.DUP_X1)
                {
                    result = offset - 1;
                } else
                {
                    result = offset;
                }
            }

            int nbOfOperands = Const.getNoOfOperands(opcode);

            switch (nbOfOperands)
            {
            case Const.UNPREDICTABLE:
                switch (opcode)
                {
                case Const.TABLESWITCH:
                    // (the offset of the last byte: the one of the next instruction follows)
                    offset = ByteCodeUtil.nextTableSwitchOffset(code, offset) - 1;
                    break;
                case Const.LOOKUPSWITCH:
                    offset = ByteCodeUtil.nextLookupSwitchOffset(code, offset) - 1;
                    break;
                case Const.WIDE:
                    offset = ByteCodeUtil.nextWideOffset(code, offset);
                    break;
                default:
                    break;
                }
                break;
            case Const.UNDEFINED:
                break;
            default:
                offset += nbOfOperands;
            }

            ++offset;
        }

        return result;
    }
}
