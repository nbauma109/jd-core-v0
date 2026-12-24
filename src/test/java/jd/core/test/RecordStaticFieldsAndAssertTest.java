package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

import org.jd.core.v1.api.loader.Loader;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Regression test for issue #555: Java records must preserve static fields
 * (including the synthetic {@code $assertionsDisabled} field used for
 * {@code assert} reconstruction) instead of clearing all fields.
 */
public class RecordStaticFieldsAndAssertTest extends AbstractTestCase {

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
    public void testRecordPreservesStaticFieldAndAssert() throws Exception {
        String source = """
                public record TaskInfoLike(String name, boolean cancellable, boolean cancelled) {
                    public static final String PARSER = "task-parser";

                    public TaskInfoLike {
                        assert cancellable || !cancelled;
                    }
                }
                """;

        Loader loader = compileToZipLoader("TaskInfoLike", source);
        String out = decompile("TaskInfoLike", loader);
        assertTrue(out, out.contains("public static final String PARSER = \"task-parser\";"));
        assertFalse(out, out.contains("$assertionsDisabled"));
        assertTrue(out, out.contains("assert "));

        // Recompile and verify runtime behavior (including AssertionError when assertions are enabled).
        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve("TaskInfoLike.java");
        Files.writeString(src, out, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertEquals(0, compiler.run(null, null, null, "-proc:none", "-d", dir.toString(), src.toString()));

        try (URLClassLoader cl = new URLClassLoader(new URL[] { dir.toUri().toURL() })) {
            cl.setDefaultAssertionStatus(true);
            Class<?> cls = cl.loadClass("TaskInfoLike");
            assertEquals("task-parser", cls.getField("PARSER").get(null));
            Constructor<?> ctor = cls.getConstructor(String.class, boolean.class, boolean.class);
            ctor.newInstance("ok", false, false);
            try {
                ctor.newInstance("bad", false, true);
                throw new AssertionError("Expected AssertionError");
            } catch (InvocationTargetException expected) {
                assertTrue(expected.getCause() instanceof AssertionError);
            }
        }
    }

    private Loader compileToZipLoader(String className, String source) throws IOException {
        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve(className + ".java");
        Files.writeString(src, source, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        int rc = compiler.run(null, null, null, "-proc:none", "-g", "-d", dir.toString(), src.toString());
        if (rc != 0) {
            throw new AssertionError("javac failed with exit code " + rc);
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos);
                Stream<Path> files = Files.walk(dir)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".class")).toList()) {
                String entry = dir.relativize(p).toString().replace('\\', '/');
                zos.putNextEntry(new ZipEntry(entry));
                Files.copy(p, zos);
                zos.closeEntry();
            }
        }
        return new ZipLoader(new ByteArrayInputStream(baos.toByteArray()));
    }
}
