package jd.core.test.fallbacks;

import java.io.IOException;
import java.io.StringReader;

/** ECJ does not copy a resource which is already held by a variable, so the statement declares none. */
public class EcjTryOnExistingResources {

    private String resource = "field";

    static int returned(StringReader reader) throws IOException {
        try (reader) {
            return reader.read();
        }
    }

    static int followed(StringReader reader) throws IOException {
        int read = 0;
        try (reader) {
            read = reader.read();
        }
        return read + 1;
    }

    static void twice(StringReader first, StringReader second) throws IOException {
        try (first) {
            first.read();
        }
        try (second) {
            second.read();
        }
    }

    int local() throws IOException {
        StringReader reader = new StringReader(resource);
        try (reader) {
            return reader.read();
        }
    }
}
