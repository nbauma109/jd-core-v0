package jd.core.test;

import static org.junit.Assert.assertTrue;

import java.io.IOException;

import org.junit.Test;

public class ReturnCastGuardsTest extends AbstractTestCase {

    @Test
    public void test() throws IOException {
        String output = decompile("jd/core/test/ReturnCastGuards");

        assertTrue(output, output.contains("return (Predicate<E>)ANY;"));
        assertTrue(output, output.contains("return this.same;"));
        assertTrue(output, output.contains("return this.linked;"));
        assertTrue(output, output.contains("return new HashMap(4, 0.5F);") || output.contains("return new HashMap<>(4, 0.5F);"));
        assertTrue(output, output.contains("return new ArrayList(source);") || output.contains("return new ArrayList<>(source);"));
    }
}
