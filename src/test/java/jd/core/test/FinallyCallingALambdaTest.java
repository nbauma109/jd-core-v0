package jd.core.test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** AbstractTestCase compiles the decompiled source and fails on any error. */
public class FinallyCallingALambdaTest extends AbstractTestCase {
    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Test
    public void finallyBlockWhichCallsAMethodWithALambda() throws Exception {
        String output = decompile("jd/core/test/FinallyCallingALambda", "17");

        assertTrue(output, output.contains("finally"));
        assertFalse(output, output.contains("finally;"));
    }
}
