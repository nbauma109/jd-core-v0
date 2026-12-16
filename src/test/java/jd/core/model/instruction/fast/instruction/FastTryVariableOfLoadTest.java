package jd.core.model.instruction.fast.instruction;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import org.apache.bcel.Const;
import org.junit.Test;

import jd.core.model.classfile.LocalVariable;
import jd.core.model.classfile.LocalVariables;
import jd.core.model.instruction.bytecode.instruction.ALoad;

public class FastTryVariableOfLoadTest {

    private static LocalVariables variablesOfSlotThree(LocalVariable variable) {
        LocalVariables variables = new LocalVariables();
        variables.add(variable);
        return variables;
    }

    @Test
    public void variableCoveringTheLoad() {
        LocalVariable variable = new LocalVariable(10, 20, 1, 2, 3);

        assertSame(variable, FastTry.variableOfLoad(variablesOfSlotThree(variable), new ALoad(Const.ALOAD, 15, 1, 3)));
    }

    @Test
    public void nearestVariableOfTheSlotWhenItsRangeStopsBeforeTheLoad() {
        LocalVariable variable = new LocalVariable(10, 5, 1, 2, 3);

        assertSame(variable, FastTry.variableOfLoad(variablesOfSlotThree(variable), new ALoad(Const.ALOAD, 40, 1, 3)));
    }

    @Test
    public void noVariableInTheSlotOfTheLoad() {
        LocalVariable variable = new LocalVariable(10, 20, 1, 2, 3);

        assertNull(FastTry.variableOfLoad(variablesOfSlotThree(variable), new ALoad(Const.ALOAD, 15, 1, 7)));
    }
}
