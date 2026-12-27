package jd.core.process.writer.visitor;

import static org.junit.Assert.assertEquals;

import java.util.Set;

import org.apache.bcel.Const;
import org.jd.core.v1.loader.ClassPathLoader;
import org.junit.Test;

import jd.core.model.instruction.bytecode.ByteCodeConstants;
import jd.core.model.instruction.bytecode.instruction.BinaryOperatorInstruction;
import jd.core.model.instruction.bytecode.instruction.IConst;
import jd.core.model.instruction.bytecode.instruction.Pop;
import jd.core.model.reference.ReferenceMap;
import jd.core.preferences.Preferences;
import jd.core.printer.InstructionPrinter;
import jd.core.printer.PlainTextPrinter;

public class DiscardedValueWriterTest {
    @Test
    public void doesNotInventTypeForUnknownSignature() {
        assertEquals("1 + 2", writeDiscarded(null, 0, 4).trim());
    }

    @Test
    public void doesNotWriteDeclarationOutsideRequestedOffsets() {
        assertEquals("", writeDiscarded("I", 4, 4));
        assertEquals("", writeDiscarded("I", 0, 0));
    }

    private static String writeDiscarded(String signature, int firstOffset, int lastOffset) {
        PlainTextPrinter text = new PlainTextPrinter();
        text.setPreferences(new Preferences());
        text.start(1, Const.MAJOR_1_3, 0);
        InstructionPrinter printer = new InstructionPrinter(text);
        printer.init(1);
        printer.startOfInstruction();
        SourceWriterVisitor writer = new SourceWriterVisitor(new ClassPathLoader(), printer, new ReferenceMap(), Set.of());
        writer.init(null, null, firstOffset, lastOffset);
        BinaryOperatorInstruction value = new BinaryOperatorInstruction(ByteCodeConstants.BINARYOP, 3, 1, 4, signature, "+",
                new IConst(ByteCodeConstants.ICONST, 1, 1, 1), new IConst(ByteCodeConstants.ICONST, 2, 1, 2));
        writer.visit(new Pop(Const.POP, 4, 1, value));
        return text.toString();
    }
}
