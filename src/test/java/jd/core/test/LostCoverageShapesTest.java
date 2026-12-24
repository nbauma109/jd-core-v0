package jd.core.test;

import org.junit.Assume;
import org.junit.Test;

import static org.junit.Assert.assertTrue;

public class LostCoverageShapesTest extends AbstractTestCase {

    @Test
    public void test() throws Exception {
        // The shapes to cover are javac's: decompiling ECJ's bytecode for this fixture is not handled yet
        Assume.assumeTrue("javac".equals(System.getProperty("test.compiler", "javac")));
        String output = decompile("jd/core/test/LostCoverageShapes", "11");
        assertTrue(output, output.contains("enumClass.getEnumConstants()"));
        assertTrue(output, output.contains("try (ObjectInputStream in = new ObjectInputStream(stream))"));
        assertTrue(output, output.contains("new Diff<>(fieldName)") || output.contains("new Diff<Boolean>(fieldName)"));
    }
}
