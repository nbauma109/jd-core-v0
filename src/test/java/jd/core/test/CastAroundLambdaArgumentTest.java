package jd.core.test;

import static org.junit.Assert.assertFalse;

import java.io.IOException;

import org.junit.Test;

public class CastAroundLambdaArgumentTest extends AbstractTestCase {

    @Test
    public void test() throws IOException {
        // (the output is compiled)
        String output = decompile("jd/core/test/CastAroundLambdaArgument");

        // the cast is written before the call, and not once more after the lambda
        assertFalse(output, output.matches("(?s).*\\) *\\(B\\).*"));
        assertFalse(output, output.matches("(?s).*\\) *\\(R\\).*"));
    }
}
