package jd.core.test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;

import org.junit.Test;

public class LabeledContinueFromInnerLoopTest extends AbstractTestCase {

    @Test
    public void test() throws IOException {
        String output = decompile("jd/core/test/LabeledContinueFromInnerLoop");

        assertTrue(output, output.contains("continue "));
        assertFalse(output, output.matches("(?s).*break label\\d+;.*"));
    }
}
