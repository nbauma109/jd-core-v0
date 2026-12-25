package jd.core.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class StringToIndexMapTest {

    @Test
    public void testPuttingAKeyAgainReplacesItsValue() {
        StringToIndexMap map = new StringToIndexMap();

        map.put("name", 1);
        map.put("name", 2);

        assertEquals(2, map.get("name"));
    }
}
