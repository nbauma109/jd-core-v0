package jd.core.test;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.apache.commons.io.IOUtils;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Test;

/** The 'return' of a switch case inside a 'try' statement used to be removed, letting the case fall through. */
public class FinallySwitchReturnsTest extends AbstractTestCase {

    @Test
    public void testJavac() throws IOException {
        assertDecompiles("/finally-switch-returns-javac17.jar", "FinallySwitchReturnsJavac17.txt");
    }

    @Test
    public void testEcj() throws IOException {
        assertDecompiles("/finally-switch-returns-ecj17.jar", "FinallySwitchReturnsEcj17.txt");
    }

    private void assertDecompiles(String jar, String expected) throws IOException {
        try (InputStream in = getClass().getResourceAsStream(jar)) {
            String output = decompile("jd/core/test/fallbacks/FinallySwitchReturns", new ZipLoader(in), "17");
            assertEquals(IOUtils.toString(getClass().getResource(expected), StandardCharsets.UTF_8), output);
        }
    }
}
