package jd.core.test;

import static org.junit.Assert.assertEquals;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.URL;
import java.net.URLClassLoader;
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

public class NestedTernaryConditionTest extends AbstractTestCase {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void nestedConditionsRetainBothBranches() throws Exception {
        Path original = compile("""
                public class NestedTernary {
                    public static void test(String s1, String s2) {
                        System.out.println("start");
                        if ((s1 == null) ? ((s2 == null) ? (s1 != null) : (s2 != null))
                                : ((s1 + s2 == null) ? (s1 != null) : (s2 != null)))
                            System.out.println("a");
                        else
                            System.out.println("b");
                        System.out.println("end");
                    }
                }
                """);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("NestedTernary.class"));
            zip.write(Files.readAllBytes(original.resolve("NestedTernary.class")));
        }
        String output = decompile("NestedTernary", new ZipLoader(new ByteArrayInputStream(bytes.toByteArray())));
        Path rebuilt = compile(output);
        for (String first : new String[] {null, "one"}) {
            for (String second : new String[] {null, "two"}) {
                assertEquals(output, run(original, first, second), run(rebuilt, first, second));
            }
        }
    }

    private Path compile(String source) throws Exception {
        Path dir = tmp.newFolder().toPath();
        Path file = dir.resolve("NestedTernary.java");
        Files.writeString(file, source, StandardCharsets.UTF_8);
        assertEquals(source, 0, ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "--release", "8", "-g:none", "-proc:none", "-d", dir.toString(), file.toString()));
        return dir;
    }

    private static String run(Path dir, String first, String second) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream previous = System.out;
        try (URLClassLoader loader = new URLClassLoader(new URL[] {dir.toUri().toURL()}, null);
                PrintStream capture = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            System.setOut(capture);
            loader.loadClass("NestedTernary").getMethod("test", String.class, String.class).invoke(null, first, second);
        } finally {
            System.setOut(previous);
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }
}
