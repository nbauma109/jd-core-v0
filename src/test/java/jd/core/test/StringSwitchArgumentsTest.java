package jd.core.test;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.apache.commons.io.IOUtils;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Test;

/** String switches, and switch expressions passed as arguments after other conditions, used to be lost. */
public class StringSwitchArgumentsTest extends AbstractTestCase {

    @Test
    public void testJavac() throws IOException {
        check("javac", "Javac");
    }

    @Test
    public void testEcj() throws IOException {
        check("ecj", "Ecj");
    }

    private void check(String compiler, String suffix) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/string-switch-arguments-" + compiler + "17.jar")) {
            String output = decompile("jd/core/test/fallbacks/StringSwitchArguments", new ZipLoader(in), "17");
            assertEquals(IOUtils.toString(getClass().getResource("StringSwitchArguments" + suffix + "17.txt"),
                    StandardCharsets.UTF_8), output);
        }
    }
}
