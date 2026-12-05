package jd.core.test;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.apache.commons.io.IOUtils;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Test;

/** A break leaving a labeled block from a loop ending with its condition used to be written as a break of the loop. */
public class LabeledBreakOutOfLoopTest extends AbstractTestCase {

    @Test
    public void testJavac() throws IOException {
        check("javac", "Javac");
    }

    @Test
    public void testEcj() throws IOException {
        check("ecj", "Ecj");
    }

    private void check(String compiler, String suffix) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/labeled-break-out-of-loop-" + compiler + "17.jar")) {
            String output = decompile("jd/core/test/fallbacks/LabeledBreakOutOfLoop", new ZipLoader(in), "17");
            assertEquals(IOUtils.toString(getClass().getResource("LabeledBreakOutOfLoop" + suffix + "17.txt"),
                    StandardCharsets.UTF_8), output);
        }
    }
}
