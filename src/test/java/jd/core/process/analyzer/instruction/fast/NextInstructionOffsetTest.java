package jd.core.process.analyzer.instruction.fast;

import static org.junit.Assert.assertEquals;

import org.apache.bcel.Const;
import org.junit.Test;

public class NextInstructionOffsetTest {
    @Test
    public void instructionWhichFollowsATableSwitch() {
        // tableswitch at 0: 3 bytes of padding, default, low, high, one target; 'return' follows at 20
        byte[] code = new byte[21];
        code[0] = (byte) Const.TABLESWITCH;
        code[11] = 0; // low = 0
        code[15] = 0; // high = 0
        code[20] = (byte) Const.RETURN;

        assertEquals(20, FastInstructionListBuilder.nextInstructionOffset(code, 0));
    }

    @Test
    public void instructionWhichFollowsALookupSwitch() {
        // lookupswitch at 1: 2 bytes of padding, default, number of pairs, one pair; 'return' follows at 20
        byte[] code = new byte[21];
        code[0] = (byte) Const.NOP;
        code[1] = (byte) Const.LOOKUPSWITCH;
        code[11] = 1; // one pair
        code[20] = (byte) Const.RETURN;

        assertEquals(20, FastInstructionListBuilder.nextInstructionOffset(code, 1));
    }

    @Test
    public void instructionWhichFollowsAnOtherInstruction() {
        byte[] code = {(byte) Const.NOP, (byte) Const.BIPUSH, 5, (byte) Const.RETURN};

        assertEquals(1, FastInstructionListBuilder.nextInstructionOffset(code, 0));
        assertEquals(3, FastInstructionListBuilder.nextInstructionOffset(code, 1));
    }
}
