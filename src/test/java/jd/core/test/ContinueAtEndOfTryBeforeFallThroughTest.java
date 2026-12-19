package jd.core.test;

import static org.junit.Assert.assertTrue;

import java.io.IOException;

import org.junit.Test;

public class ContinueAtEndOfTryBeforeFallThroughTest extends AbstractTestCase {

    @Test
    public void test() throws IOException {
        String output = decompile("jd/core/test/ContinueAtEndOfTryBeforeFallThrough");

        // the catch must reach the append of the character: it is not in an else branch
        assertTrue(output, output.contains("continue;"));
        assertTrue(output, !output.contains("} else {\n/*    */         builder.append") && !output.matches("(?s).*\\belse\\b\\s*\\{\\s*(/\\*[^*]*\\*/\\s*)?builder\\.append.*"));
    }
}
