package jd.core.test;

import org.junit.Test;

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
    }

    @Test
    public void testFailable() throws Exception {
        String output = decompile("org/apache/commons/lang3/function/Failable");
        assertTrue(output, output.contains("class Failable"));
    }

    @Test
    public void testSingleLineBlockRealignment() throws Exception {
        String output = decompile("org/apache/commons/lang3/builder/DiffBuilder");
        assertTrue(output, output.contains("class DiffBuilder"));
    }
}
