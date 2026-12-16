package jd.core.test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The shapes of the code of Commons Codec which the decompiler did not get right. AbstractTestCase compiles the
 * decompiled sources and fails on any error.
 */
public class CodecPatternsTest extends AbstractTestCase {
    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Test
    public void decompiledSourcesCompile() throws Exception {
        String output = decompile("jd/core/test/CodecPatterns", "17");

        // An assignment operator, the loosest operator, is parenthesized as the operand of another operator
        assertTrue(output, output.contains("(crc >>>= 8)"));
        // The elements of an array of booleans are conditions
        assertTrue(output, output.contains("if (SHIFT[i])"));
        // The cast which the compiler adds to the generic result of the call is not written before the values of the loop
        assertFalse(output, output.contains("(Set)"));
        // The variable of the iterator of the loop, which has no entry in the table of the compiler, is not the variable
        // of the table which used the slot before it: this one is declared where it is assigned
        assertFalse(output, output.contains("String remainder;"));
    }
}
