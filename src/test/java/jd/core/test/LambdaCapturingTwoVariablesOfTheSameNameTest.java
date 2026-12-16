package jd.core.test;

import org.junit.Test;

/** AbstractTestCase compiles the decompiled source and fails on any error. */
public class LambdaCapturingTwoVariablesOfTheSameNameTest extends AbstractTestCase {
    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Test
    public void eachVariableIsAssignedOnce() throws Exception {
        decompile("jd/core/test/LambdaCapturingTwoVariablesOfTheSameName", "17");
    }
}
