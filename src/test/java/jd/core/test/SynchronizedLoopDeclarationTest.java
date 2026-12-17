package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * A variable assigned in a synchronized block and read after it is declared once, before the block. javac gives it two
 * ranges (one in the block, one after it) and ECJ does not: the output is not the same for both, but it must compile.
 */
public class SynchronizedLoopDeclarationTest extends AbstractTestCase {

    @Test
    public void test() throws IOException {
        // (the output is compiled: a variable declared in the block and read after it would not compile)
        String output = decompile("jd/core/test/SynchronizedLoopDeclaration");

        Matcher declarations = Pattern.compile("boolean isWaiting\\b").matcher(output);
        int count = 0;
        while (declarations.find()) {
            count++;
        }
        assertEquals(output, 1, count);
        int declaration = output.indexOf("boolean isWaiting");
        int block = output.indexOf("synchronized (this)");
        assertTrue(output, declaration < block);
    }
}
