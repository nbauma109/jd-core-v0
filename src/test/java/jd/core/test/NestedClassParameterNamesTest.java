package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.tools.ToolProvider;

import org.jd.core.v1.util.ZipLoader;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** The generated names of the parameters of a nested class are the ones which JD-Core V1 generates for them. */
public class NestedClassParameterNamesTest extends AbstractTestCase {

    private static final String SOURCE = """
            public class Outer {
                static class Member {
                    void first(int a) {
                    }

                    static class Deeper {
                        void second(int a) {
                        }
                    }
                }
            }
            """;

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Override
    protected boolean recompile() {
        return false;
    }

    @Test
    public void testParameterNamesTellTheNestingDepth() throws Exception {
        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve("Outer.java");
        Files.writeString(src, SOURCE, StandardCharsets.UTF_8);
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null, "-proc:none", "-d", dir.toString(),
                src.toString()));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (String name : new String[] { "Outer.class", "Outer$Member.class", "Outer$Member$Deeper.class" }) {
                zip.putNextEntry(new ZipEntry(name));
                zip.write(Files.readAllBytes(dir.resolve(name)));
                zip.closeEntry();
            }
        }

        String out = decompile("Outer", new ZipLoader(new ByteArrayInputStream(bytes.toByteArray())));

        assertTrue(out, out.contains("void first(int param1Int)"));
        assertTrue(out, out.contains("void second(int param2Int)"));
    }
}
