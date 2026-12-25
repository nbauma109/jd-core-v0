package jd.core.test;

import org.junit.Test;

import static org.junit.Assert.assertTrue;

/** ECJ's instance initializers read the captured variables from the constructor parameters, not from fields. */
public class AnonymousInitializerCaptureTest extends AbstractTestCase {

    @Test
    public void test() throws Exception {
        String output = decompile("jd/core/test/AnonymousInitializerCapture");
        // With ECJ, the concatenation starts with an empty string
        assertTrue(output, output.replace("\"\" + ", "").contains("setName(name + id);"));
        assertTrue(output, output.contains("setPriority((int)ratio + ids.length + names.length);"));
        assertTrue(output, output.contains("setPriority(priority + (int)id);"));
        assertTrue(output, output.contains("setDefaultAssertionStatus(name.isEmpty());"));
        assertTrue(output, output.contains("setPackageAssertionStatus(name, priority > 0);"));
        assertTrue(output, output.contains("setName(label);"));
        assertTrue(output, output.contains("setPriority(size);"));
        assertTrue(output, output.contains("setName(AnonymousInitializerCapture.this.describe());"));
        assertTrue(output, output.contains("setPriority(AnonymousInitializerCapture.this.rank);"));
        assertTrue(output, output.contains("join(AnonymousInitializerCapture.this.describe(), 0);"));
        assertTrue(output, output.contains("setName(first);"));
        assertTrue(output, output.contains("setName(\"\" + second);"));
    }
}
