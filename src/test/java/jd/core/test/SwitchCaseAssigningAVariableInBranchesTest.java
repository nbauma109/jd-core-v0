package jd.core.test;

import org.junit.Test;

/** AbstractTestCase compiles the decompiled source and fails on any error. */
public class SwitchCaseAssigningAVariableInBranchesTest extends AbstractTestCase {
    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Test
    public void variableOfACaseIsDeclaredOnce() throws Exception {
        decompile("jd/core/test/SwitchCaseAssigningAVariableInBranches", "17");
    }
}
