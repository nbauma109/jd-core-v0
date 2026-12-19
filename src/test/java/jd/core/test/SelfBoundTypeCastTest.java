package jd.core.test;

import static org.junit.Assert.assertTrue;

import java.io.IOException;

import org.junit.Test;

public class SelfBoundTypeCastTest extends AbstractTestCase {

    @Test
    public void test() throws IOException {
        // (the output is compiled: the diamond cannot infer the type variable from this)
        String output = decompile("jd/core/test/SelfBoundTypeCast");

        assertTrue(output, output.contains("(S)this"));
    }
}
