package jd.core.test;

import org.apache.commons.io.IOUtils;
import org.junit.Test;

import jd.core.model.reference.ReferenceMap;

import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class NameClashTest extends AbstractTestCase {

    @Test
    public void test() throws Exception {
        String output = decompile("jd/core/test/NameClash");
        assertEquals(IOUtils.toString(expectedResource("NameClash.txt"), StandardCharsets.UTF_8), output);
    }

    @Test
    public void removedReferenceCanBeAddedAgain() {
        ReferenceMap map = new ReferenceMap();
        map.add("a/Type");
        map.remove("a/Type");
        map.add("a/Type");
        assertTrue(map.contains("a/Type"));
    }
}
