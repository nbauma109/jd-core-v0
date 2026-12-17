package jd.core.util;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ReleaseApiTest {

    private static final String TO_STRING_CHARSET = "(Ljava/nio/charset/Charset;)Ljava/lang/String;";

    @Test
    public void methodAddedAfterTheRelease() {
        // ByteArrayOutputStream.toString(Charset) exists since the release 10
        assertFalse(ReleaseApi.hasMethod("java/io/ByteArrayOutputStream", "toString", TO_STRING_CHARSET, 8));
        assertFalse(ReleaseApi.hasMethod("java/io/ByteArrayOutputStream", "toString", TO_STRING_CHARSET, 9));
    }

    @Test
    public void methodWhichExistsInTheRelease() {
        assertTrue(ReleaseApi.hasMethod("java/io/ByteArrayOutputStream", "toString", TO_STRING_CHARSET, 10));
        assertTrue(ReleaseApi.hasMethod("java/io/ByteArrayOutputStream", "toString", "()Ljava/lang/String;", 8));
        assertTrue(ReleaseApi.hasMethod("java/lang/Object", "hashCode", "()I", 8));
    }

    @Test
    public void classAddedAfterTheRelease() {
        // java.lang.Record exists since the release 16
        assertFalse(ReleaseApi.hasMethod("java/lang/Record", "hashCode", "()I", 11));
        assertTrue(ReleaseApi.hasMethod("java/lang/Record", "hashCode", "()I", 16));
    }

    @Test
    public void unknownClassAndReleasesWhichCannotBeChecked() {
        assertTrue(ReleaseApi.hasMethod("org/apache/commons/io/IOUtils", "toString", "()Ljava/lang/String;", 8));
        // before the release 8, 'ct.sym' says nothing
        assertTrue(ReleaseApi.hasMethod("java/io/ByteArrayOutputStream", "toString", TO_STRING_CHARSET, 5));
        // the release of the running JDK is the one of its classes
        assertTrue(ReleaseApi.hasMethod("java/io/ByteArrayOutputStream", "toString", TO_STRING_CHARSET,
                Runtime.version().feature()));
    }
}
