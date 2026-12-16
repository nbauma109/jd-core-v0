package jd.core.test;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** AbstractTestCase compiles the decompiled source and fails on any error. */
public class LoopVariablesOfTheSameNameAndTypeTest extends AbstractTestCase {
    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Test
    public void eachLoopDeclaresItsVariable() throws Exception {
        String output = decompile("jd/core/test/LoopVariablesOfTheSameNameAndType", "17");

        // the variable of the first loop is not declared before it
        assertEquals(output, 0, output.split("Builder builder;", -1).length - 1);
    }
}
