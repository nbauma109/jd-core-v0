package jd.core.test;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.apache.commons.io.IOUtils;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Test;

/** ECJ try-with-resources statements on existing variables used to be decompiled into their cleanup code. */
public class EcjTryOnExistingResourcesTest extends AbstractTestCase {

    @Test
    public void testEcj() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/ecj-try-existing-17.jar")) {
            String output = decompile("jd/core/test/fallbacks/EcjTryOnExistingResources", new ZipLoader(in), "17");
            assertEquals(IOUtils.toString(getClass().getResource("EcjTryOnExistingResources.txt"),
                    StandardCharsets.UTF_8), output);
        }
    }
}
