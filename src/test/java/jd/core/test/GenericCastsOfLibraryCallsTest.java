package jd.core.test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;

import org.junit.Test;

public class GenericCastsOfLibraryCallsTest extends AbstractTestCase {

    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Test
    public void test() throws IOException {
        // (the output is compiled)
        String output = decompile("jd/core/test/GenericCastsOfLibraryCalls", "17");

        // the cast which the compiler adds to the result of a generic call is not written
        assertTrue(output, output.contains("Objects.requireNonNull(mapper, \"mapper\").apply(value)"));
        assertTrue(output, output.contains("condensed.add(Objects.requireNonNull(constant, "));
        assertTrue(output, output.contains("Arrays.asList(enumClass.getEnumConstants())"));
        assertFalse(output, output.contains("(Enum"));
        // the unchecked casts of the source are written
        assertTrue(output, output.contains("(Class<T>)cls.getComponentType()"));
        assertTrue(output, output.contains("(Class<T>)object.getClass()"));
        assertTrue(output, output.contains("(Stream<E>)of(stream).filter(clazz::isInstance)"));
    }
}
