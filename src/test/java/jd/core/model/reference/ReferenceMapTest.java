package jd.core.model.reference;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ReferenceMapTest {

    @Test
    public void testAddClassReferencePlainClass() {
        ReferenceMap map = new ReferenceMap();
        map.addClassReference("java/lang/String");
        assertTrue(map.contains("java/lang/String"));
    }

    @Test
    public void testAddClassReferenceObjectArray() {
        ReferenceMap map = new ReferenceMap();
        map.addClassReference("[[Ljava/lang/String;");
        assertTrue(map.contains("java/lang/String"));
        assertFalse(map.contains("[[Ljava/lang/String;"));
    }

    @Test
    public void testAddClassReferencePrimitiveArray() {
        ReferenceMap map = new ReferenceMap();
        map.addClassReference("[I");
        assertTrue(map.values().isEmpty());
    }
}
