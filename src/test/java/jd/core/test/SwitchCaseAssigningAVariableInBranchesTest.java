package jd.core.test;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** AbstractTestCase compiles the decompiled source and fails on any error. */
public class SwitchCaseAssigningAVariableInBranchesTest extends AbstractTestCase {
    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Test
    public void variableOfACaseIsDeclaredOnce() throws Exception {
        String output = decompile("jd/core/test/SwitchCaseAssigningAVariableInBranches", "17");

        // one declaration for each case: the variable of the second case is not declared again in its branches
        assertEquals(output, 2, output.split("String indentPad", -1).length - 1);
    }
}
