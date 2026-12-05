package jd.core.test;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.apache.commons.io.IOUtils;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Test;

/** Without line numbers, the statements ending a loop used to be taken for its update. */
public class ForLoopsWithoutLineNumbersTest extends AbstractTestCase {

    @Test
    public void testJavac() throws IOException {
        check("javac", "Javac");
    }

    @Test
    public void testEcj() throws IOException {
        check("ecj", "Ecj");
    }

    private void check(String compiler, String suffix) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/for-loops-without-line-numbers-" + compiler + "17.jar")) {
            String output = decompile("jd/core/test/fallbacks/ForLoopsWithoutLineNumbers", new ZipLoader(in), "17");
            assertEquals(IOUtils.toString(getClass().getResource("ForLoopsWithoutLineNumbers" + suffix + "17.txt"),
                    StandardCharsets.UTF_8), output);
        }
    }
}
