package jd.core.model.instruction.bytecode.instruction;

import org.apache.bcel.Const;

/** A switch on strings, whose keys are the indexes of the string constants of its cases. */
public class StringSwitch extends LookupSwitch
{
    public StringSwitch(int offset, int lineNumber, Instruction key, int defaultOffset, int[] offsets, int[] keys)
    {
        super(Const.LOOKUPSWITCH, offset, lineNumber, key, defaultOffset, offsets, keys);
    }
}
