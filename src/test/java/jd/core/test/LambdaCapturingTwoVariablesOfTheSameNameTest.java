package jd.core.test;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** AbstractTestCase compiles the decompiled source and fails on any error. */
public class LambdaCapturingTwoVariablesOfTheSameNameTest extends AbstractTestCase {
    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Test
    public void eachVariableIsAssignedOnce() throws Exception {
        String output = decompile("jd/core/test/LambdaCapturingTwoVariablesOfTheSameName", "17");

        // each variable is declared where it is assigned, not once before the first block
        assertEquals(output, 2, output.split("String factoryClass = ", -1).length - 1);
    }
}
