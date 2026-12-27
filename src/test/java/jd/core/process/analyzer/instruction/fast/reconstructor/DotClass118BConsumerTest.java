package jd.core.process.analyzer.instruction.fast.reconstructor;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.util.List;

import org.apache.bcel.Const;
import org.junit.Test;

import jd.core.model.instruction.bytecode.ByteCodeConstants;
import jd.core.model.instruction.bytecode.instruction.DupStore;
import jd.core.model.instruction.bytecode.instruction.IConst;
import jd.core.model.instruction.bytecode.instruction.Pop;
import jd.core.model.instruction.bytecode.instruction.Return;
import jd.core.process.analyzer.classfile.visitor.ReplaceDupLoadVisitor;

public class DotClass118BConsumerTest {
    @Test
    public void doesNotScanPastUnrelatedStatement() {
        DupStore cachedClass = duplicateAt(1);
        Pop laterConsumer = new Pop(Const.POP, 5, 1, cachedClass.getDupLoad1());
        ReplaceDupLoadVisitor visitor = new ReplaceDupLoadVisitor(cachedClass, constantAt(1));

        DotClass118BReconstructor.visitConsumer(
                List.of(duplicateAt(2), new Return(Const.RETURN, 4, 1), laterConsumer), 0, visitor);

        assertNull(visitor.getParentFound());
        assertSame(cachedClass.getDupLoad1(), laterConsumer.getObjectref());
    }

    @Test
    public void handlesArraySetupWithoutFollowingConsumer() {
        DupStore cachedClass = duplicateAt(1);
        DupStore unrelated = duplicateAt(2);
        ReplaceDupLoadVisitor visitor = new ReplaceDupLoadVisitor(cachedClass, constantAt(1));
        var original = unrelated.getObjectref();

        DotClass118BReconstructor.visitConsumer(List.of(unrelated), 0, visitor);

        assertNull(visitor.getParentFound());
        assertSame(original, unrelated.getObjectref());
    }

    private static DupStore duplicateAt(int offset) {
        return new DupStore(ByteCodeConstants.DUPSTORE, offset, 1, constantAt(offset));
    }

    private static IConst constantAt(int offset) {
        return new IConst(ByteCodeConstants.ICONST, offset, 1, 1);
    }
}
