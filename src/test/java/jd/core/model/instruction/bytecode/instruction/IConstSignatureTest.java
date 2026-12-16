package jd.core.model.instruction.bytecode.instruction;

import static org.junit.Assert.assertEquals;

import org.apache.bcel.Const;
import org.junit.Test;

public class IConstSignatureTest {

    private static String signatureAfter(int value, String requested) {
        IConst constant = new IConst(Const.SIPUSH, 0, 1, value);
        constant.setReturnedSignature(requested);
        return constant.getSignature();
    }

    @Test
    public void characterOnlyHoldsTheValuesOfACharacter() {
        assertEquals("C", signatureAfter(200, "C"));
        assertEquals("B", signatureAfter(-2, "C"));
        assertEquals("I", signatureAfter(70000, "C"));
    }

    @Test
    public void byteOnlyHoldsTheValuesOfAByte() {
        assertEquals("B", signatureAfter(100, "B"));
        assertEquals("S", signatureAfter(300, "B"));
        assertEquals("B", signatureAfter(-100, "B"));
        assertEquals("S", signatureAfter(-200, "B"));
    }

    @Test
    public void shortOnlyHoldsTheValuesOfAShort() {
        assertEquals("S", signatureAfter(-300, "S"));
        assertEquals("I", signatureAfter(-40000, "S"));
        assertEquals("I", signatureAfter(70000, "S"));
    }

    @Test
    public void otherTypesAreAlwaysTaken() {
        assertEquals("I", signatureAfter(5, "I"));
        assertEquals("C", new IConst(Const.LDC, 0, 1, 40000).getSignature());
        assertEquals("X", signatureAfter(5, "X"));
    }
}
