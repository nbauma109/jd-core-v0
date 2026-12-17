package jd.core.test;

import static org.junit.Assert.assertEquals;

import java.io.IOException;

import org.junit.Test;

public class OverloadNotOverridingTest extends AbstractTestCase {

    @Test
    public void test() throws IOException {
        // (the output is compiled: an @Override on test(String) is an error)
        String output = decompile("jd/core/test/OverloadNotOverriding");

        assertEquals(output, 1, output.split("@Override", -1).length - 1);
    }
}
