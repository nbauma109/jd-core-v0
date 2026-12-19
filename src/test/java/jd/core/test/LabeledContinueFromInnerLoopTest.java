package jd.core.test;

import static org.junit.Assert.assertTrue;

import java.io.IOException;

import org.junit.Test;

public class LabeledContinueFromInnerLoopTest extends AbstractTestCase {

    @Test
    public void test() throws IOException {
        String output = decompile("jd/core/test/LabeledContinueFromInnerLoop");

        // the jump to the update of the outer loop is a 'continue'
        assertTrue(output, output.contains("continue label"));
        // (the other method is compiled and decompiled too)
        assertTrue(output, output.contains("labeledBreakOfLoopWithoutUpdate"));
    }
}
