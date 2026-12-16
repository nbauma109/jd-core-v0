package jd.core.test;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** AbstractTestCase compiles the decompiled source and fails on any error. */
public class SlotReuseAfterBlocksTest extends AbstractTestCase {
    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Test
    public void loopVariablesDoNotTakeTheVariablesWhichEnded() throws Exception {
        String output = decompile("jd/core/test/SlotReuseAfterBlocks");

        assertTrue(output, output.contains("for (String string : strings)"));
        assertTrue(output, output.contains("for (Integer number : numbers)"));
    }
}
