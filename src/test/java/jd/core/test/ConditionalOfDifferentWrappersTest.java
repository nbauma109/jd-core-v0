package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The decompiled conditional operator must not unbox its operands, which would give a Double for "12". */
public class ConditionalOfDifferentWrappersTest extends AbstractTestCase {
    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Test
    public void operandsAreNotUnboxed() throws Exception {
        String output = decompile("jd/core/test/ConditionalOfDifferentWrappers", "17");

        assertTrue(output, output.contains("(Number)Double.valueOf(s) : Long.valueOf(s)"));
        // the same wrapper twice needs no cast
        assertEquals(output, 2, output.split("\\(Number\\)", -1).length - 1);
    }
}
