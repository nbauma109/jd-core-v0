package jd.core.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import jd.core.model.instruction.bytecode.ByteCodeConstants;

public class SignatureUtilTest {
    private static final int INT_OR_SMALLER = ByteCodeConstants.TBF_INT_INT | ByteCodeConstants.TBF_INT_SHORT
            | ByteCodeConstants.TBF_INT_BYTE | ByteCodeConstants.TBF_INT_CHAR;

    @Test
    public void dimensionsOfAnArray() {
        assertEquals(0, SignatureUtil.countDimensionOfArray("I"));
        assertEquals(2, SignatureUtil.countDimensionOfArray("[[I"));
        // '[L[?;' is a dimension written the other way
        assertEquals(3, SignatureUtil.countDimensionOfArray("[L[Ljava/lang/String;"));
    }

    @Test
    public void skippedSignatureOfAnArrayOfArrays() {
        char[] signature = "[L[Ljava/lang/String;I".toCharArray();

        assertEquals(signature.length - 1, SignatureUtil.skipSignature(signature, signature.length, 0));
    }

    @Test
    public void innerNameOfAType() {
        assertEquals("java/lang/String", SignatureUtil.getInnerName("[Ljava/lang/String;"));
        assertEquals("I", SignatureUtil.getInnerName("[I"));
    }

    @Test
    public void returnedSignatureOfAMethod() {
        assertEquals("V", SignatureUtil.getMethodReturnedSignature("(I)V"));
        assertNull(SignatureUtil.getMethodReturnedSignature("I"));
    }

    @Test
    public void typesWhichAnArgumentOrAReturnedValueAllows() {
        assertEquals(INT_OR_SMALLER, SignatureUtil.createArgOrReturnBitFields("I"));
        assertEquals(ByteCodeConstants.TBF_INT_SHORT | ByteCodeConstants.TBF_INT_BYTE,
                SignatureUtil.createArgOrReturnBitFields("S"));
        assertEquals(ByteCodeConstants.TBF_INT_BYTE, SignatureUtil.createArgOrReturnBitFields("B"));
        assertEquals(ByteCodeConstants.TBF_INT_CHAR, SignatureUtil.createArgOrReturnBitFields("C"));
        assertEquals(INT_OR_SMALLER | ByteCodeConstants.TBF_INT_BOOLEAN, SignatureUtil.createArgOrReturnBitFields("X"));
        assertEquals(INT_OR_SMALLER, SignatureUtil.createArgOrReturnBitFields("Y"));
        assertEquals(ByteCodeConstants.TBF_INT_BOOLEAN, SignatureUtil.createArgOrReturnBitFields("Z"));
        assertEquals(0, SignatureUtil.createArgOrReturnBitFields("Ljava/lang/String;"));
    }

    @Test
    public void biggestTypeOfTheTypesWhichAreAllowed() {
        assertEquals("I", SignatureUtil.getSignatureFromTypesBitField(INT_OR_SMALLER));
        assertEquals("S", SignatureUtil.getSignatureFromTypesBitField(
                ByteCodeConstants.TBF_INT_SHORT | ByteCodeConstants.TBF_INT_BYTE));
        assertEquals("C", SignatureUtil.getSignatureFromTypesBitField(
                ByteCodeConstants.TBF_INT_CHAR | ByteCodeConstants.TBF_INT_BYTE));
        assertEquals("B", SignatureUtil.getSignatureFromTypesBitField(ByteCodeConstants.TBF_INT_BYTE));
        assertEquals("Z", SignatureUtil.getSignatureFromTypesBitField(ByteCodeConstants.TBF_INT_BOOLEAN));
        assertEquals("I", SignatureUtil.getSignatureFromTypesBitField(0));
    }

    @Test
    public void nameOfATypeAsASignature() {
        assertEquals("", SignatureUtil.createTypeName(""));
        assertEquals("[I", SignatureUtil.createTypeName("[I"));
        assertEquals("Ljava/lang/String;", SignatureUtil.createTypeName("Ljava/lang/String;"));
        assertEquals("TT;", SignatureUtil.createTypeName("TT;"));
        assertEquals("Ljava/lang/String;", SignatureUtil.createTypeName("java/lang/String"));
        assertEquals("LTree;", SignatureUtil.createTypeName("Tree"));
    }
}
