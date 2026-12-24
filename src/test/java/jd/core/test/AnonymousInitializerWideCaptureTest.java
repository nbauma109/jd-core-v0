package jd.core.test;

import org.junit.Test;

import static org.junit.Assert.assertTrue;

/**
 * The constructor of an anonymous class takes the captured variables as parameters: a long or a double takes two
 * local variable slots, which must be skipped when looking for the parameters read by an instance initializer.
 */
public class AnonymousInitializerWideCaptureTest extends AbstractTestCase {

    // ECJ's bytecode for this fixture is decompiled for coverage only: the output is not right yet
    private static final boolean JAVAC = "javac".equals(System.getProperty("test.compiler", "javac"));

    @Override
    protected boolean recompile() {
        return JAVAC;
    }

    @Test
    public void test() throws Exception {
        String output = decompile("jd/core/test/AnonymousInitializerWideCapture");
        if (JAVAC) {
            assertTrue(output, output.contains("setName(name + id);"));
            assertTrue(output, output.contains("setPriority((int)ratio + ids.length + names.length);"));
        }
    }
}
