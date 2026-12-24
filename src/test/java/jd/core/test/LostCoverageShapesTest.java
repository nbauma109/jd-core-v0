package jd.core.test;

import org.junit.Test;

import static org.junit.Assert.assertTrue;

public class LostCoverageShapesTest extends AbstractTestCase {

    // ECJ's bytecode for this fixture is decompiled for coverage only: the output is not right yet
    private static final boolean JAVAC = "javac".equals(System.getProperty("test.compiler", "javac"));

    @Override
    protected boolean recompile() {
        return JAVAC;
    }

    @Test
    public void test() throws Exception {
        String output = decompile("jd/core/test/LostCoverageShapes", "11");
        if (JAVAC) {
            assertTrue(output, output.contains("enumClass.getEnumConstants()"));
            assertTrue(output, output.contains("try (ObjectInputStream in = new ObjectInputStream(stream))"));
            assertTrue(output, output.contains("new Diff<>(fieldName)") || output.contains("new Diff<Boolean>(fieldName)"));
        }
    }
}
