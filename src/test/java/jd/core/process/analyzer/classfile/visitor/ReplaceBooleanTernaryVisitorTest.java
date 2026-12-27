package jd.core.process.analyzer.classfile.visitor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import org.apache.bcel.Const;
import org.jd.core.v1.loader.ClassPathLoader;
import org.junit.Test;

import jd.core.model.classfile.ClassFile;
import jd.core.model.classfile.LocalVariable;
import jd.core.model.classfile.LocalVariables;
import jd.core.model.instruction.bytecode.ByteCodeConstants;
import jd.core.model.instruction.bytecode.instruction.IConst;
import jd.core.model.instruction.bytecode.instruction.IfInstruction;
import jd.core.model.instruction.bytecode.instruction.IStore;
import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.bytecode.instruction.TernaryOperator;
import jd.core.process.deserializer.ClassFileDeserializer;

public class ReplaceBooleanTernaryVisitorTest {
    private final ReplaceBooleanTernaryVisitor visitor = new ReplaceBooleanTernaryVisitor(null, new LocalVariables());

    @Test
    public void foldsBothBranchesWithKnownBooleanSibling() {
        IfInstruction comparison = comparison();
        TernaryOperator inner = ternary(comparison, constant(1), constant(0));
        TernaryOperator outer = ternary(comparison(), inner, comparison());
        visitor.visit(outer);
        assertSame(comparison, outer.getValue1());
        assertEquals(ByteCodeConstants.CMP_EQ, comparison.getCmp());

        IfInstruction inverted = comparison();
        TernaryOperator reversed = ternary(inverted, constant(0), constant(1));
        TernaryOperator second = ternary(comparison(), comparison(), reversed);
        visitor.visit(second);
        assertSame(inverted, second.getValue2());
        assertEquals(ByteCodeConstants.CMP_MAX_INDEX - ByteCodeConstants.CMP_EQ, inverted.getCmp());
    }

    @Test
    public void stillFoldsAssignmentToBooleanLocal() throws Exception {
        ClassFile classFile = ClassFileDeserializer.deserialize(new ClassPathLoader(),
                "jd/core/process/analyzer/classfile/visitor/ReplaceBooleanTernaryVisitorTest");
        var constants = classFile.getConstantPool();
        LocalVariables locals = new LocalVariables(new LocalVariable(0, 20, constants.addConstantUtf8("flag"),
                constants.addConstantUtf8("Z"), 1));
        IfInstruction test = comparison();
        IStore store = new IStore(Const.ISTORE, 10, 1, 1, ternary(test, constant(1), constant(0)));
        new ReplaceBooleanTernaryVisitor(classFile, locals).visit(store);
        assertSame(test, store.getValueref());
        assertEquals(ByteCodeConstants.CMP_EQ, test.getCmp());
    }

    @Test
    public void doesNotFoldOtherIntegerPairs() {
        for (int[] pair : new int[][] {{0, 0}, {0, 2}, {1, 1}, {1, 2}, {-1, 2}, {2, -1}}) {
            IfInstruction test = comparison();
            TernaryOperator inner = ternary(test, constant(pair[0]), constant(pair[1]));
            TernaryOperator outer = ternary(comparison(), comparison(), inner);
            visitor.visit(outer);
            assertSame(inner, outer.getValue2());
            assertEquals(ByteCodeConstants.CMP_EQ, test.getCmp());
        }
    }

    @Test
    public void requiresBooleanSiblingAndBranchPosition() {
        TernaryOperator child = ternary(comparison(), constant(0), constant(1));
        assertNull(visitor.match(ternary(comparison(), child, constant(7)), child));
        assertNull(visitor.match(ternary(comparison(), constant(7), child), child));
        assertNull(visitor.match(ternary(child, comparison(), comparison()), child));
        assertNull(visitor.match(ternary(comparison(), child, null), child));
        assertNull(visitor.match(comparison(), child));
        assertNull(new ReplaceBooleanTernaryVisitor(null, null).match(ternary(comparison(), child, comparison()), child));
        assertEquals(ByteCodeConstants.CMP_EQ, ((IfInstruction) child.getTest()).getCmp());
    }

    private static TernaryOperator ternary(Instruction test, Instruction first, Instruction second) {
        return new TernaryOperator(ByteCodeConstants.TERNARYOP, 10, 1, test, first, second);
    }

    private static IfInstruction comparison() {
        return new IfInstruction(ByteCodeConstants.IF, 2, 1, ByteCodeConstants.CMP_EQ, constant(1), 5);
    }

    private static IConst constant(int value) {
        return new IConst(ByteCodeConstants.ICONST, 1, 1, value);
    }
}
