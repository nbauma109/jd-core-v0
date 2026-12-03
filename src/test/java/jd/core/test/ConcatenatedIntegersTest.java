package jd.core.test;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.apache.commons.io.IOUtils;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Test;

/** Without debug information, concatenated booleans and chars used to be declared and printed as integers. */
public class ConcatenatedIntegersTest extends AbstractTestCase {

    @Test
    public void testJavac() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/concatenated-integers-javac17.jar")) {
            String output = decompile("jd/core/test/fallbacks/ConcatenatedIntegers", new ZipLoader(in), "17");
            assertEquals(IOUtils.toString(getClass().getResource("ConcatenatedIntegersJavac17.txt"),
                    StandardCharsets.UTF_8), output);
        }
    }
}
