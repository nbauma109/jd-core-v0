package jd.core.test;

import org.junit.Test;

import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;

public class ThisDotValDollarInLambdaTest extends AbstractTestCase {

    @Test
    public void testFalsePositive() throws Exception {
        String output = decompile("jd/core/test/ThisDotValDollar");
        assertNotNull(output);
        assertNotEquals(-1, output.indexOf("this.val$"));
    }
}
