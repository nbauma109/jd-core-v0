package jd.core.test;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** AbstractTestCase compiles the decompiled source and fails on any error. */
public class WildcardListCastTest extends AbstractTestCase {
    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Test
    public void wildcardIsCastToTheTypeVariable() throws Exception {
        String output = decompile("jd/core/test/WildcardListCast");

        assertTrue(output, output.contains("(List<T>)"));
        assertTrue(output, output.contains("(Map<K, V>)"));
        assertTrue(output, output.contains("(Map<String, V>)"));
        assertTrue(output, output.contains("(List<E>)"));
    }
}
