package jd.core.test;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.apache.commons.io.IOUtils;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Test;

/** 'synchronized' blocks left by a 'throw' or by a nested 'return' used to be decompiled into byte code or lost. */
public class SynchronizedExitsTest extends AbstractTestCase {

    @Test
    public void testJavac() throws IOException {
        assertDecompiles("/synchronized-exits-javac17.jar", "SynchronizedExitsJavac17.txt");
    }

    @Test
    public void testEcj() throws IOException {
        assertDecompiles("/synchronized-exits-ecj17.jar", "SynchronizedExitsEcj17.txt");
    }

    private void assertDecompiles(String jar, String expected) throws IOException {
        try (InputStream in = getClass().getResourceAsStream(jar)) {
            String output = decompile("jd/core/test/fallbacks/SynchronizedExits", new ZipLoader(in), "17");
            assertEquals(IOUtils.toString(getClass().getResource(expected), StandardCharsets.UTF_8), output);
        }
    }
}
