package jd.core.test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;

import org.junit.Test;

public class LambdaArgumentsOfCallsTest extends AbstractTestCase {

    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Test
    public void test() throws IOException {
        // (the output is compiled)
        String output = decompile("jd/core/test/LambdaArgumentsOfCalls", "17");

        // the group of tests is not written again after the lambda
        assertTrue(output, output.contains("allMatch(ch -> Character.isLowerCase((char)ch));"));
        // the method references which follow the second lambda are written after it
        String normalized = output.replace("\r\n", "\n").replace("\n      , ", ", ");
        assertTrue(output, normalized.contains("(a, t) -> a.add((CharSequence)toString.apply(t)), StringJoiner::merge, StringJoiner::toString"));
        assertFalse(output, output.contains("StringJoiner::merge(a, t)"));
    }
}
