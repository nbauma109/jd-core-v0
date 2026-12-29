package jd.core.process.analyzer.instruction.fast.visitor;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import jd.core.model.instruction.bytecode.ByteCodeConstants;
import jd.core.model.instruction.bytecode.instruction.IConst;
import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.fast.FastConstants;
import jd.core.model.instruction.fast.instruction.FastTest2Lists;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

public class AbstractReplaceInstructionVisitorTest {

    private static IConst iconst(int offset, int value) {
        return new IConst(ByteCodeConstants.ICONST, offset, 1, value);
    }

    private static FastTest2Lists ifElse(Instruction test, Instruction thenInst, Instruction elseInst) {
        List<Instruction> thenList = new ArrayList<>();
        thenList.add(thenInst);
        List<Instruction> elseList = new ArrayList<>();
        elseList.add(elseInst);
        return new FastTest2Lists(FastConstants.IF_ELSE, 0, 1, 10, test, thenList, elseList);
    }

    @Test
    public void testReplaceInIfElseTest() {
        Instruction test = iconst(1, 1);
        Instruction thenInst = iconst(2, 2);
        Instruction elseInst = iconst(3, 3);
        Instruction replacement = iconst(9, 9);
        FastTest2Lists ft2l = ifElse(test, thenInst, elseInst);

        ReplaceInstructionVisitor visitor = new ReplaceInstructionVisitor(1, replacement);
        visitor.visit(ft2l);

        assertSame(replacement, ft2l.getTest());
        assertSame(thenInst, ft2l.getInstructions().get(0));
        assertSame(elseInst, ft2l.getInstructions2().get(0));
        assertSame(test, visitor.getOldInstruction());
    }

    @Test
    public void testReplaceInIfElseThenBranch() {
        Instruction test = iconst(1, 1);
        Instruction thenInst = iconst(2, 2);
        Instruction elseInst = iconst(3, 3);
        Instruction replacement = iconst(9, 9);
        FastTest2Lists ft2l = ifElse(test, thenInst, elseInst);

        ReplaceInstructionVisitor visitor = new ReplaceInstructionVisitor(2, replacement);
        visitor.visit(ft2l);

        assertSame(test, ft2l.getTest());
        assertSame(replacement, ft2l.getInstructions().get(0));
        assertSame(elseInst, ft2l.getInstructions2().get(0));
        assertSame(thenInst, visitor.getOldInstruction());
    }

    @Test
    public void testReplaceInIfElseElseBranch() {
        Instruction test = iconst(1, 1);
        Instruction thenInst = iconst(2, 2);
        Instruction elseInst = iconst(3, 3);
        Instruction replacement = iconst(9, 9);
        FastTest2Lists ft2l = ifElse(test, thenInst, elseInst);

        ReplaceInstructionVisitor visitor = new ReplaceInstructionVisitor(3, replacement);
        visitor.visit(ft2l);

        assertSame(test, ft2l.getTest());
        assertSame(thenInst, ft2l.getInstructions().get(0));
        assertSame(replacement, ft2l.getInstructions2().get(0));
        assertSame(elseInst, visitor.getOldInstruction());
    }

    @Test
    public void testNoMatchInIfElse() {
        Instruction test = iconst(1, 1);
        Instruction thenInst = iconst(2, 2);
        Instruction elseInst = iconst(3, 3);
        Instruction replacement = iconst(9, 9);
        FastTest2Lists ft2l = ifElse(test, thenInst, elseInst);

        ReplaceInstructionVisitor visitor = new ReplaceInstructionVisitor(99, replacement);
        visitor.visit(ft2l);

        assertSame(test, ft2l.getTest());
        assertSame(thenInst, ft2l.getInstructions().get(0));
        assertSame(elseInst, ft2l.getInstructions2().get(0));
        assertNull(visitor.getOldInstruction());
    }

    @Test
    public void testUnsupportedOpcode() {
        Instruction unsupported = new IConst(999, 1, 1, 0);
        ReplaceInstructionVisitor visitor = new ReplaceInstructionVisitor(99, iconst(9, 9));
        visitor.visit(unsupported);

        assertNull(visitor.getOldInstruction());
    }
}
