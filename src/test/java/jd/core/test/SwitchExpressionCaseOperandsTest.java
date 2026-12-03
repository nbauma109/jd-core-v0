package jd.core.test;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.apache.commons.io.IOUtils;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Test;

/** Switch expressions used as operands inside the cases of another one used to be lost without any error. */
public class SwitchExpressionCaseOperandsTest extends AbstractTestCase {

    @Test
    public void testJavac() throws IOException {
        check("javac", "Javac");
    }

    @Test
    public void testEcj() throws IOException {
        check("ecj", "Ecj");
    }

    private void check(String compiler, String suffix) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/switch-expression-case-operands-" + compiler + "17.jar")) {
            String output = decompile("jd/core/test/fallbacks/SwitchExpressionCaseOperands", new ZipLoader(in), "17");
            assertEquals(IOUtils.toString(getClass().getResource("SwitchExpressionCaseOperands" + suffix + "17.txt"),
                    StandardCharsets.UTF_8), output);
        }
    }
}
