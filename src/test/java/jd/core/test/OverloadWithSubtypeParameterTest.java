package jd.core.test;

import static org.junit.Assert.assertTrue;

import java.io.IOException;

import org.junit.Test;

public class OverloadWithSubtypeParameterTest extends AbstractTestCase {

    @Test
    public void test() throws IOException {
        String output = decompile("jd/core/test/OverloadWithSubtypeParameter");

        assertTrue(output, output.contains("count((InputStream)first, (InputStream)second)"));
    }
}
