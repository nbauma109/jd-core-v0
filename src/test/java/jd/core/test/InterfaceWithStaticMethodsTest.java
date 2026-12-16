package jd.core.test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** AbstractTestCase compiles the decompiled source and fails on any error. */
public class InterfaceWithStaticMethodsTest extends AbstractTestCase {
    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Test
    public void staticAndPrivateMethodsAreNotDefaultMethods() throws Exception {
        String output = decompile("jd/core/test/InterfaceWithStaticMethods", "17");

        assertTrue(output, output.contains("static InterfaceWithStaticMethods named("));
        assertTrue(output, output.contains("default String described()"));
        assertFalse(output, output.contains("default static"));
        assertFalse(output, output.contains("default private"));
    }
}
