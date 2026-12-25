package jd.core.test;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** AbstractTestCase compiles the decompiled source and fails on any error. */
public class EnumConstantsForEachTest extends AbstractTestCase {
    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Test
    public void elementKeepsTheTypeVariable() throws Exception {
        String output = decompile("jd/core/test/EnumConstantsForEach");

        assertTrue(output, output.contains("for (E "));
        assertTrue(output, output.contains("for (T "));
        assertTrue(output, output.contains("for (String "));
    }
}
