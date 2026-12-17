package jd.core.test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;

import org.junit.Test;

public class LongDecrementTest extends AbstractTestCase {

    @Test
    public void test() throws IOException {
        String output = decompile("jd/core/test/LongDecrement");

        assertTrue(output, output.contains("n--"));
        assertFalse(output, output.contains("n++"));
    }
}
