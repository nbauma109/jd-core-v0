package jd.core.test;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.apache.commons.io.IOUtils;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Test;

/** Without debug information, the lambdas used names of variables which did not exist for the ones they capture. */
public class CapturedVariablesWithoutDebugInfoTest extends AbstractTestCase {

    @Test
    public void testJavac() throws IOException {
        check("javac", "Javac");
    }

    @Test
    public void testEcj() throws IOException {
        check("ecj", "Ecj");
    }

    private void check(String compiler, String suffix) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/captured-variables-without-debug-info-" + compiler + "17.jar")) {
            String output = decompile("jd/core/test/fallbacks/CapturedVariablesWithoutDebugInfo", new ZipLoader(in), "17");
            assertEquals(IOUtils.toString(getClass().getResource("CapturedVariablesWithoutDebugInfo" + suffix + "17.txt"),
                    StandardCharsets.UTF_8), output);
        }
    }
}
