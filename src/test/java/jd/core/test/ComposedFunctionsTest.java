package jd.core.test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;

import org.junit.Test;

public class ComposedFunctionsTest extends AbstractTestCase {

    @Test
    public void test() throws IOException {
        // (the output is compiled)
        String output = decompile("jd/core/test/ComposedFunctions");

        // the call on this is not applied to a value cast to the type variable twice
        assertTrue(output, output.contains("after.apply(apply("));
        assertFalse(output, output.contains("apply((T)apply("));
        assertTrue(output, output.contains("apply(before.apply(v))") || output.contains("apply((T)before.apply(v))"));
    }
}
