package jd.core.test;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** AbstractTestCase compiles the decompiled source and fails on any error. */
public class WildcardResultReturnedAsTypeVariableTest extends AbstractTestCase {
    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Test
    public void resultOfAWildcardIsCastToTheTypeVariable() throws Exception {
        String output = decompile("jd/core/test/WildcardResultReturnedAsTypeVariable", "17");

        assertTrue(output, output.contains("(T)"));
    }
}
