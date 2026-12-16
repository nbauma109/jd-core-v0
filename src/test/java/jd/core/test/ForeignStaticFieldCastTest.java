package jd.core.test;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** AbstractTestCase compiles the decompiled source and fails on any error. */
public class ForeignStaticFieldCastTest extends AbstractTestCase {
    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Test
    public void castOfAFieldOfAnotherClassIsKept() throws Exception {
        String output = decompile("jd/core/test/ForeignStaticFieldCast");

        assertTrue(output, output.contains("(String)ForeignStaticFieldOwner.values.get(0)")
                || output.contains("(String) ForeignStaticFieldOwner.values.get(0)"));
    }
}
