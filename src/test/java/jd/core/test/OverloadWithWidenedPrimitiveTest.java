package jd.core.test;

import static org.junit.Assert.assertTrue;

import java.io.IOException;

import org.junit.Test;

public class OverloadWithWidenedPrimitiveTest extends AbstractTestCase {

    @Test
    public void test() throws IOException {
        String output = decompile("jd/core/test/OverloadWithWidenedPrimitive");

        assertTrue(output, output.contains("setRate((double)rate)"));
    }
}
