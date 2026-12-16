package jd.core.process.analyzer.util;

import org.apache.bcel.Const;

/**
 * The offsets of the instructions of the byte code, computed here: the value which ByteCodeUtil of jd-util gives for the
 * switches and the wide instructions is the offset of the last byte of the instruction in some versions of the
 * library, and the one of the next instruction in others.
 */
public final class InstructionOffsets
{
    private InstructionOffsets() {
    }

    /** @return the offset of the instruction which follows the one at the offset */
    public static int next(byte[] code, int offset)
    {
        final int opcode = code[offset] & 255;

        return switch (opcode)
        {
            case Const.TABLESWITCH -> nextTableSwitch(code, offset);
            case Const.LOOKUPSWITCH -> nextLookupSwitch(code, offset);
            case Const.WIDE -> offset + ((code[offset + 1] & 255) == Const.IINC ? 6 : 4);
            default -> offset + 1 + Const.getNoOfOperands(opcode);
        };
    }

    /**
     * @return the offset which jd-util has always given for an instruction other than a switch: the one of the next
     *         instruction, except for a wide instruction, for which it is the one of its last byte. The decompiled
     *         output depends on it for the wide instructions: use {@link #next(byte[], int)} for new code.
     */
    public static int nextLegacy(byte[] code, int offset)
    {
        return (code[offset] & 255) == Const.WIDE ? last(code, offset) : next(code, offset);
    }

    /** @return the offset of the last byte of the instruction at the offset */
    public static int last(byte[] code, int offset)
    {
        return next(code, offset) - 1;
    }

    private static int nextTableSwitch(byte[] code, int offset)
    {
        // The operands start at the next multiple of 4: default, low, high, then one target for each value
        int index = (offset + 4) & ~3;
        int low = readInt(code, index + 4);
        int high = readInt(code, index + 8);

        return index + 12 + 4 * (high - low + 1);
    }

    private static int nextLookupSwitch(byte[] code, int offset)
    {
        // default, the number of pairs, then a value and a target for each pair
        int index = (offset + 4) & ~3;
        int pairs = readInt(code, index + 4);

        return index + 8 + 8 * pairs;
    }

    private static int readInt(byte[] code, int index)
    {
        return (code[index] & 255) << 24 | (code[index + 1] & 255) << 16 | (code[index + 2] & 255) << 8 | code[index + 3] & 255;
    }
}
