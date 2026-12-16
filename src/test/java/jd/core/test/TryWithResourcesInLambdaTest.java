package jd.core.test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;

import org.jd.core.v1.util.ZipLoader;
import org.junit.Test;

/**
 * A try-with-resources, as javac 8 expands it, in a lambda which captures variables: the lambda is analyzed twice, and the
 * variable of the exception, removed by the first analysis, is needed by the second. The sources of the class are in
 * try-with-resources-in-lambda-javac-8.java.txt.
 */
public class TryWithResourcesInLambdaTest extends AbstractTestCase {
    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Test
    public void test() throws Exception {
        check("/try-with-resources-in-lambda-javac-8.jar");
    }

    /** javac 11 and later write another expansion, whatever the release: the exception table is read from the bytecode again. */
    @Test
    public void testJavac17Release8() throws Exception {
        check("/try-with-resources-in-lambda-javac-17-release-8.jar");
    }

    private void check(String jar) throws Exception {
        try (InputStream in = getClass().getResourceAsStream(jar)) {
            String output = decompile("jd/core/test/TryWithResourcesInLambda", new ZipLoader(in), "17");
            assertTrue(output, output.contains("try (Scanner scanner = open(kind, mode, l))"));
            assertFalse(output, output.contains("Byte code"));
            assertFalse(output, output.contains("???"));
        }
    }
}
