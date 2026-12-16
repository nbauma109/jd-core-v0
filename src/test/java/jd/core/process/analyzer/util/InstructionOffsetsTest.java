package jd.core.process.analyzer.util;

import static org.junit.Assert.assertEquals;

import org.apache.bcel.Const;
import org.junit.Test;

public class InstructionOffsetsTest {
    @Test
    public void instructionWhichFollowsATableSwitch() {
        // tableswitch at 0: 3 bytes of padding, default, low = 0, high = 0, one target; 'return' follows at 20
        byte[] code = new byte[21];
        code[0] = (byte) Const.TABLESWITCH;
        code[20] = (byte) Const.RETURN;

        assertEquals(20, InstructionOffsets.next(code, 0));
        assertEquals(19, InstructionOffsets.last(code, 0));
    }

    @Test
    public void tableSwitchWhichStartsAfterAnotherInstruction() {
        // tableswitch at 3: no padding, default, low = 1, high = 3, three targets; 'return' follows at 28
        byte[] code = new byte[29];
        code[3] = (byte) Const.TABLESWITCH;
        code[11] = 1;
        code[15] = 3;
        code[28] = (byte) Const.RETURN;

        assertEquals(28, InstructionOffsets.next(code, 3));
    }

    @Test
    public void instructionWhichFollowsALookupSwitch() {
        // lookupswitch at 1: 2 bytes of padding, default, number of pairs, one pair; 'return' follows at 20
        byte[] code = new byte[21];
        code[1] = (byte) Const.LOOKUPSWITCH;
        code[11] = 1;
        code[20] = (byte) Const.RETURN;

        assertEquals(20, InstructionOffsets.next(code, 1));
        assertEquals(19, InstructionOffsets.last(code, 1));
    }

    @Test
    public void instructionWhichFollowsAWideInstruction() {
        byte[] wideLoad = {(byte) Const.WIDE, (byte) Const.ILOAD, 1, 0, (byte) Const.RETURN};
        byte[] wideIncrement = {(byte) Const.WIDE, (byte) Const.IINC, 1, 0, 0, 5, (byte) Const.RETURN};

        assertEquals(4, InstructionOffsets.next(wideLoad, 0));
        assertEquals(6, InstructionOffsets.next(wideIncrement, 0));
    }

    @Test
    public void legacyOffsetOfAWideInstructionIsItsLastByte() {
        byte[] wideLoad = {(byte) Const.WIDE, (byte) Const.ILOAD, 1, 0, (byte) Const.RETURN};
        byte[] switchCode = new byte[21];
        switchCode[0] = (byte) Const.TABLESWITCH;

        assertEquals(3, InstructionOffsets.nextLegacy(wideLoad, 0));
        assertEquals(20, InstructionOffsets.nextLegacy(switchCode, 0));
        assertEquals(1, InstructionOffsets.nextLegacy(new byte[] {(byte) Const.NOP, (byte) Const.RETURN}, 0));
    }

    @Test
    public void instructionWhichFollowsAnOtherInstruction() {
        byte[] code = {(byte) Const.NOP, (byte) Const.BIPUSH, 5, (byte) Const.RETURN};

        assertEquals(1, InstructionOffsets.next(code, 0));
        assertEquals(3, InstructionOffsets.next(code, 1));
    }
}
