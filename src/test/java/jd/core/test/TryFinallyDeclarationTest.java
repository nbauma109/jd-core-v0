package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;

import org.junit.Test;

public class TryFinallyDeclarationTest extends AbstractTestCase {

    @Test
    public void test() throws IOException {
        // (the output is compiled: a variable declared after the statement cannot be assigned in it)
        String output = decompile("jd/core/test/TryFinallyDeclaration");

        assertEquals(output, 1, output.split("long skipped", -1).length - 1);
        assertTrue(output, output.indexOf("long skipped") < output.indexOf("try"));
    }
}
