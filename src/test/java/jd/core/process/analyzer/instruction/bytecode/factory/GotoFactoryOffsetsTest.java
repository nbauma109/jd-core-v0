package jd.core.process.analyzer.instruction.bytecode.factory;

import static org.junit.Assert.assertEquals;

import org.apache.bcel.Const;
import org.junit.Test;

/** The offsets which GotoFactory computes walk over the instructions of variable length. */
public class GotoFactoryOffsetsTest {
    /** A goto, a load, the instruction of variable length, then a constant: the last value is the constant. */
    private static byte[] codeAround(int offsetOfInstruction, int length, int... opcodes) {
        byte[] code = new byte[offsetOfInstruction + length + 1];
        code[0] = (byte) Const.GOTO;
        code[3] = (byte) Const.ALOAD_0;
        for (int i = 0; i < opcodes.length; i++) {
            code[offsetOfInstruction + i] = (byte) opcodes[i];
        }
        code[offsetOfInstruction + length] = (byte) Const.ICONST_1;
        return code;
    }

    @Test
    public void secondValueAfterATableSwitch() {
        // tableswitch at 4: 3 bytes of padding, default, low, high, one target
        byte[] code = codeAround(4, 20, Const.TABLESWITCH);

        assertEquals(24, GotoFactory.search2ndValueOffset(code, 0, code.length));
    }

    @Test
    public void secondValueAfterALookupSwitch() {
        // lookupswitch at 4: 3 bytes of padding, default, number of pairs (1), one pair
        byte[] code = codeAround(4, 20, Const.LOOKUPSWITCH);
        code[15] = 1;

        assertEquals(24, GotoFactory.search2ndValueOffset(code, 0, code.length));
    }

    @Test
    public void secondValueAfterAWideIncrement() {
        byte[] code = codeAround(4, 6, Const.WIDE, Const.IINC);

        assertEquals(10, GotoFactory.search2ndValueOffset(code, 0, code.length));
    }

    @Test
    public void secondValueAfterAWideLoad() {
        byte[] code = codeAround(4, 4, Const.WIDE, Const.ILOAD);

        assertEquals(8, GotoFactory.search2ndValueOffset(code, 0, code.length));
    }

    @Test
    public void offsetFollowingAnInstruction() {
        byte[] table = codeAround(4, 20, Const.TABLESWITCH);
        byte[] lookup = codeAround(4, 20, Const.LOOKUPSWITCH);
        lookup[15] = 1;
        byte[] wideIncrement = codeAround(4, 6, Const.WIDE, Const.IINC);
        byte[] wideLoad = codeAround(4, 4, Const.WIDE, Const.ILOAD);
        byte[] push = {(byte) Const.BIPUSH, 5, (byte) Const.RETURN};

        assertEquals(24, GotoFactory.followingOffset(table, 4));
        assertEquals(24, GotoFactory.followingOffset(lookup, 4));
        assertEquals(10, GotoFactory.followingOffset(wideIncrement, 4));
        assertEquals(8, GotoFactory.followingOffset(wideLoad, 4));
        assertEquals(2, GotoFactory.followingOffset(push, 0));
    }
}
