package jd.core.test;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.apache.commons.io.IOUtils;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Test;

/** Switches on strings compiled by ECJ used to be decompiled into the tests of their hash codes. */
public class StringSwitchesTest extends AbstractTestCase {

    @Test
    public void testJavac() throws IOException {
        assertDecompiles("/string-switches-javac17.jar", "StringSwitches", "StringSwitchesJavac17.txt");
    }

    @Test
    public void testEcj() throws IOException {
        assertDecompiles("/string-switches-ecj17.jar", "StringSwitches", "StringSwitchesEcj17.txt");
    }

    @Test
    public void testReusedSlot() throws IOException {
        assertDecompiles("/string-switch-slots-javac17.jar", "StringSwitchSlots", "StringSwitchSlotsJavac17.txt");
    }

    private void assertDecompiles(String jar, String fixture, String expected) throws IOException {
        String name = "jd/core/test/fallbacks/" + fixture;
        try (InputStream in = getClass().getResourceAsStream(jar)) {
            String output = decompile(name, new ZipLoader(in), "17");
            assertEquals(IOUtils.toString(getClass().getResource(expected), StandardCharsets.UTF_8), output);
        }
    }
}
