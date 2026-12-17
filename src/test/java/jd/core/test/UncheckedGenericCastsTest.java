package jd.core.test;

import java.io.IOException;

import org.junit.Test;

public class UncheckedGenericCastsTest extends AbstractTestCase {

    @Test
    public void test() throws IOException {
        // (the output is compiled)
        decompile("jd/core/test/UncheckedGenericCasts");
    }
}
