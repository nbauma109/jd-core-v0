package jd.core.test;

import org.junit.Assume;
import org.junit.Test;

import static org.junit.Assert.assertTrue;

/**
 * The constructor of an anonymous class takes the captured variables as parameters: a long or a double takes two
 * local variable slots, which must be skipped when looking for the parameters read by an instance initializer.
 */
public class AnonymousInitializerWideCaptureTest extends AbstractTestCase {

    @Test
    public void test() throws Exception {
        // The shapes to cover are javac's: decompiling ECJ's bytecode for this fixture is not handled yet
        Assume.assumeTrue("javac".equals(System.getProperty("test.compiler", "javac")));
        String output = decompile("jd/core/test/AnonymousInitializerWideCapture");
        assertTrue(output, output.contains("setName(name + id);"));
        assertTrue(output, output.contains("setPriority((int)ratio + ids.length + names.length);"));
    }
}
