package jd.core.test;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Shapes which only classes compiled for Java 8 have, such as the synthetic constructors giving access to private
 * ones: decompiled from the commons-lang3 jar of the class path.
 */
public class Lang3ClassPathTest extends AbstractTestCase {

    @Test
    public void testSyntheticAccessConstructor() throws Exception {
        String output = decompile("org/apache/commons/lang3/concurrent/EventCountCircuitBreaker");
        assertTrue(output, output.contains("class StateStrategyClosed"));
        // No trace of the parameter which the synthetic constructor adds
        assertTrue(output, output.contains("new StateStrategyClosed()"));
    }

    @Test
    public void testFailable() throws Exception {
        String output = decompile("org/apache/commons/lang3/function/Failable");
        assertTrue(output, output.contains("class Failable"));
        assertTrue(output, output.contains("for (FailableRunnable<?> runnable : resources)"));
    }

    @Test
    public void testSingleLineBlockRealignment() throws Exception {
        String output = decompile("org/apache/commons/lang3/builder/DiffBuilder");
        assertTrue(output, output.contains("class DiffBuilder"));
        assertTrue(output, output.contains("return this.equals || lhs == rhs ? this : add(fieldName, () -> Boolean.valueOf(lhs)"));
    }

    @Test
    public void testCapturedVariablesInAnonymousClassesWithinLambdas() throws Exception {
        String output = decompile("org/apache/commons/lang3/ClassUtils");
        assertTrue(output, output.contains("new Iterator<Class<?>>()"));
        assertFalse(output, output.contains("this.val$"));
    }
}
