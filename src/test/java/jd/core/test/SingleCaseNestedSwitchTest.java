package jd.core.test;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.apache.commons.io.IOUtils;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Test;

/** A switch expression with a single case, inside a case of another one, used to be left empty. */
public class SingleCaseNestedSwitchTest extends AbstractTestCase {

    @Test
    public void testJavac() throws IOException {
        check("javac", "Javac");
    }

    @Test
    public void testEcj() throws IOException {
        check("ecj", "Ecj");
    }

    private void check(String compiler, String suffix) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/single-case-nested-switch-" + compiler + "17.jar")) {
            String output = decompile("jd/core/test/fallbacks/SingleCaseNestedSwitch", new ZipLoader(in), "17");
            assertEquals(IOUtils.toString(getClass().getResource("SingleCaseNestedSwitch" + suffix + "17.txt"),
                    StandardCharsets.UTF_8), output);
        }
    }
}
