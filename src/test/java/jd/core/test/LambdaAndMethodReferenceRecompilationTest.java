package jd.core.test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The decompiled sources must compile: AbstractTestCase compiles them, and fails on any error. */
public class LambdaAndMethodReferenceRecompilationTest extends AbstractTestCase {

    @Test
    public void methodReferencesKeepTheirBoundReceiver() throws Exception {
        String output = decompile("jd/core/test/BoundReceiverMethodReference", "17");
        assertTrue(output, output.contains("BoundReceiverMethodReference.this::value"));
        assertTrue(output, output.contains("BoundReceiverMethodReference.this.name::length"));
        assertTrue(output, output.contains("this.name::length"));
        assertTrue(output, output.contains("this::value"));
    }

    @Test
    public void lambdaWhoseBodyIsACallWithALambdaArgument() throws Exception {
        String output = decompile("jd/core/test/NestedLambdaArgument", "17");
        assertTrue(output, output.contains("second.length()"));
        // The ';' ends the statement which contains the lambda, not the expression which is its body
        assertFalse(output, output.contains("; )"));
        assertFalse(output, output.contains("; ;"));
        assertTrue(output, output.contains("x -> accept(y -> y));"));
    }
}
