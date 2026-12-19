package jd.core.test;

import static org.junit.Assert.assertTrue;

import java.io.IOException;

import org.junit.Assume;
import org.junit.Test;

public class SerializableFunctionCastTest extends AbstractTestCase {

    @Test
    public void test() throws IOException {
        // (the output is compiled: a raw Function does not accept the method reference)
        String output = decompile("jd/core/test/SerializableFunctionCast");

        // (the lambda stays serializable: ECJ does not write the casts of the intersection, there is nothing to rebuild)
        Assume.assumeTrue("javac".equals(System.getProperty("test.compiler", "javac")));
        assertTrue(output, output.contains("(Function<Path, String> & java.io.Serializable)")
                || output.contains("(Function<Path, String> & Serializable)"));
    }
}
