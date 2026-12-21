package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

import org.jd.core.v1.util.ZipLoader;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Before Java 11 the compiler gives a class which calls the private constructor of another class of the same file a
 * synthetic constructor with one more parameter, the type of which is an empty class: the call passes null to it.
 */
public class SyntheticAccessConstructorTest extends AbstractTestCase {
    private static final String SOURCE = """
            package synth;

            public class SyntheticAccess {
                static class Base {
                    private Base(int number, String text) {
                    }
                }

                static class Derived extends Base {
                    Derived() {
                        super(1, "text");
                    }
                }

                static Base create() {
                    return new Base(2, "other");
                }
            }
            """;

    @Rule
    public TemporaryFolder temporary = new TemporaryFolder();

    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Test
    public void test() throws Exception {
        byte[] jar = compileToJar();

        String output = decompile("synth/SyntheticAccess", new ZipLoader(new ByteArrayInputStream(jar)), "8");

        // the argument of the synthetic parameter is not written
        assertTrue(output, output.contains("super(1, \"text\")"));
        assertTrue(output, output.contains("new Base(2, \"other\")"));
        assertFalse(output, output.contains("null"));
    }

    private byte[] compileToJar() throws IOException {
        Path sources = temporary.newFolder("sources").toPath();
        Path classes = temporary.newFolder("classes").toPath();
        Path file = sources.resolve("synth/SyntheticAccess.java");
        Files.createDirectories(file.getParent());
        Files.writeString(file, SOURCE, StandardCharsets.UTF_8);

        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertNotNull("A JDK is needed to compile the source", compiler);
        int status = compiler.run(null, null, null, "-proc:none", "-nowarn", "--release", "8", "-d", classes.toString(),
                file.toString());
        assertEquals(0, status);

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes); Stream<Path> files = Files.walk(classes)) {
            for (Path classFile : (Iterable<Path>) files.filter(Files::isRegularFile).sorted()::iterator) {
                zip.putNextEntry(new ZipEntry(classes.relativize(classFile).toString().replace('\\', '/')));
                zip.write(Files.readAllBytes(classFile));
                zip.closeEntry();
            }
        }
        return bytes.toByteArray();
    }
}
