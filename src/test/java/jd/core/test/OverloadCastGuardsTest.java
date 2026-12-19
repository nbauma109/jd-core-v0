package jd.core.test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;

import org.junit.Test;

public class OverloadCastGuardsTest extends AbstractTestCase {

    @Test
    public void test() throws IOException {
        String output = decompile("jd/core/test/OverloadCastGuards");

        // a cast hides the overload which takes the type of the argument
        assertTrue(output, output.contains("take((Base)leaf, 1)"));
        assertTrue(output, output.contains("pick((OverloadCastGuards.Base)leaf, 1)"));
        assertTrue(output, output.contains("put((double)value)"));
        assertTrue(output, output.contains("mixed((Base)leaf, (Base)mid)"));
        // no other overload fits the types of the arguments: no cast
        assertTrue(output, output.contains("put(count, other)"));
        assertTrue(output, output.contains("put(value)"));
        assertTrue(output, output.contains("take(base, 1)"));
        assertFalse(output, output.contains("(Base)base"));
    }
}
