package jd.core.test;

import static org.junit.Assert.assertTrue;

import java.io.IOException;

import org.junit.Test;

public class UncheckedGenericCastsTest extends AbstractTestCase {

    @Test
    public void test() throws IOException {
        // (the output is compiled)
        String output = decompile("jd/core/test/UncheckedGenericCasts");

        assertTrue(output, output.contains("return (Predicate<T>)FALSE;"));
        assertTrue(output, output.contains("return (Predicate<T>)ANY;"));
        assertTrue(output, output.contains("return (List<E>)new ArrayList<>(this.causes);"));
        assertTrue(output, output.contains("return (Comparable<String>[])EMPTY;"));
    }
}
