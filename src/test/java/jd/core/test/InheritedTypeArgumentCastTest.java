package jd.core.test;

import static org.junit.Assert.assertFalse;

import java.io.IOException;

import org.junit.Test;

public class InheritedTypeArgumentCastTest extends AbstractTestCase {

    @Test
    public void test() throws IOException {
        // (the output is compiled: a raw Stream types the parameter of the lambda as an Object)
        String output = decompile("jd/core/test/InheritedTypeArgumentCast");

        assertFalse(output, output.contains("(Stream)unwrap()"));
    }
}
