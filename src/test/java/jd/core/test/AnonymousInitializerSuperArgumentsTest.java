package jd.core.test;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** The arguments of the super constructor call must not hide the instance initializer of an anonymous class. */
public class AnonymousInitializerSuperArgumentsTest extends AbstractTestCase {

    @Test
    public void test() throws Exception {
        String output = decompile("jd/core/test/AnonymousInitializerSuperArguments");
        assertTrue(output, output.contains("new Thread(\"constant\")"));
        assertTrue(output, output.contains("setPriority(1);") || output.contains("setPriority(MIN_PRIORITY);"));
        assertTrue(output, output.contains("new Thread(group, name)"));
        assertTrue(output, output.contains("setDaemon(true);"));
        assertTrue(output, output.contains("new Thread(group, null, \"wide\", stackSize)"));
        assertTrue(output, output.contains("setDaemon(false);"));
        assertTrue(output, output.contains("Thread.yield();"));
        assertFalse(output, output.contains("super("));
    }
}
