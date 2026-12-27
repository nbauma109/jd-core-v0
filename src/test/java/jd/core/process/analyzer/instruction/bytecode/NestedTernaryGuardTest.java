package jd.core.process.analyzer.instruction.bytecode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.apache.bcel.Const;
import org.junit.Test;

import jd.core.model.instruction.bytecode.ByteCodeConstants;
import jd.core.model.instruction.bytecode.instruction.ConditionalBranchInstruction;
import jd.core.model.instruction.bytecode.instruction.ComplexConditionalBranchInstruction;
import jd.core.model.instruction.bytecode.instruction.Goto;
import jd.core.model.instruction.bytecode.instruction.IConst;
import jd.core.model.instruction.bytecode.instruction.IfInstruction;
import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.bytecode.instruction.Return;
import jd.core.model.instruction.bytecode.instruction.Switch;

public class NestedTernaryGuardTest {
    private static final int TRUE_TARGET = 40;
    private static final int FALSE_TARGET = 50;

    /** a ? (b ? c : d) : e, where each true leaf skips to the same body. */
    private static List<Instruction> condition() {
        return new ArrayList<>(List.of(test(10, 30), test(12, 20), test(14, FALSE_TARGET), jump(16, TRUE_TARGET),
                test(20, FALSE_TARGET), jump(22, TRUE_TARGET), test(30, FALSE_TARGET), body(40), body(50)));
    }

    @Test
    public void nestedConditionWithNoExternalEntryIsFolded() {
        List<Instruction> instructions = condition();
        instructions.add(0, switchAt(2, 10, 40));
        instructions.add(jump(60, 10));
        ComparisonInstructionAnalyzer.aggregateNestedTernaryConditions(instructions);
        assertEquals(5, instructions.size());
        assertTrue(instructions.get(1) instanceof ComplexConditionalBranchInstruction);
        assertEquals(FALSE_TARGET, ((ComplexConditionalBranchInstruction) instructions.get(1)).getJumpOffset());
    }

    @Test
    public void rejectsExternalEntries() {
        // Both explicit branches and switch targets may enter the interior of a condition.
        for (Instruction entry : List.of(jump(2, 20), switchAt(2, 20, 40), switchAt(2, 40, 20))) {
            List<Instruction> instructions = condition();
            instructions.add(0, entry);
            unchanged(instructions);
        }
        List<Instruction> backwards = condition();
        backwards.add(jump(60, 20));
        unchanged(backwards);
    }

    @Test
    public void rejectsDifferentExitsAndIncompleteTrees() {
        rejectedReplacement(3, jump(16, 20)); // first goto is not an exit
        rejectedReplacement(3, jump(16, 51)); // first goto skips the true body
        rejectedReplacement(5, jump(22, 42)); // another leaf has a different exit
        rejectedReplacement(0, test(10, 8)); // backwards condition
        rejectedReplacement(0, test(10, 12)); // empty left branch
        rejectedReplacement(0, test(10, 35)); // empty right branch
        rejectedReplacement(1, jump(12, TRUE_TARGET)); // a subtree starts with a goto
        rejectedReplacement(1, test(12, FALSE_TARGET)); // a leaf consumes multiple tests
        rejectedReplacement(6, test(30, TRUE_TARGET)); // last test does not skip the true body
        List<Instruction> endsWithGoto = condition();
        endsWithGoto.set(6, jump(30, TRUE_TARGET));
        unchanged(endsWithGoto);
        List<Instruction> incomplete = condition();
        incomplete.subList(7, 9).clear();
        unchanged(incomplete);
    }

    @Test
    public void ignoresOrdinaryTestsWithoutTwoGotoExits() {
        unchanged(new ArrayList<>(List.of(test(10, FALSE_TARGET), body(40), body(50))));
    }

    @Test
    public void limitsPathologicalNestingWithoutMutatingTests() {
        // Each inner condition has one true-path leaf, then another condition on its false path.
        int trueTarget = 1000;
        int falseTarget = 1010;
        List<Instruction> instructions = new ArrayList<>();
        for (int i = 0; i < 65; i++) {
            int offset = 10 + i * 6;
            instructions.add(test(offset, offset + 6));
            instructions.add(test(offset + 2, falseTarget));
            instructions.add(jump(offset + 4, trueTarget));
        }
        instructions.add(test(400, falseTarget));
        instructions.add(body(trueTarget));
        instructions.add(body(falseTarget));
        unchanged(instructions);
    }

    private static void rejectedReplacement(int index, Instruction replacement) {
        List<Instruction> instructions = condition();
        instructions.set(index, replacement);
        unchanged(instructions);
    }

    private static void unchanged(List<Instruction> instructions) {
        List<Instruction> before = List.copyOf(instructions);
        List<Integer> comparisons = comparisons(instructions);
        ComparisonInstructionAnalyzer.aggregateNestedTernaryConditions(instructions);
        assertEquals(before, instructions);
        assertEquals(comparisons, comparisons(instructions));
    }

    private static List<Integer> comparisons(List<Instruction> instructions) {
        return instructions.stream().filter(ConditionalBranchInstruction.class::isInstance)
                .map(ConditionalBranchInstruction.class::cast).map(ConditionalBranchInstruction::getCmp).toList();
    }

    private static IfInstruction test(int offset, int target) {
        return new IfInstruction(ByteCodeConstants.IF, offset, 1, ByteCodeConstants.CMP_EQ,
                new IConst(Const.ICONST_0, offset - 1, 1, 0), target - offset);
    }

    private static Goto jump(int offset, int target) {
        return new Goto(Const.GOTO, offset, 1, target - offset);
    }

    private static Return body(int offset) {
        return new Return(Const.RETURN, offset, 2);
    }

    private static Switch switchAt(int offset, int defaultTarget, int caseTarget) {
        return new Switch(Const.TABLESWITCH, offset, 1, new IConst(Const.ICONST_0, offset - 1, 1, 0),
                defaultTarget - offset, new int[] {caseTarget - offset});
    }
}
