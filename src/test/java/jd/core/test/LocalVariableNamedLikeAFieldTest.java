package jd.core.test;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** AbstractTestCase compiles the decompiled source and fails on any error. */
public class LocalVariableNamedLikeAFieldTest extends AbstractTestCase {
    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Test
    public void fieldHiddenByALocalVariableIsQualified() throws Exception {
        String output = decompile("jd/core/test/LocalVariableNamedLikeAField", "17");

        assertTrue(output, output.contains("= LocalVariableNamedLikeAField.factories;"));
    }
}
