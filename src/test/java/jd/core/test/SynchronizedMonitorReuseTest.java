package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
 * Regression test for issue #550: reusing a synthetic {@code synchronized}
 * monitor slot for an enhanced-for {@code Iterator} after exiting the monitor
 * must not emit undeclared {@code ???} placeholders.
 */
public class SynchronizedMonitorReuseTest extends AbstractTestCase {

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
    public void testIteratorAfterSynchronizedSnapshot() throws Exception {
        String source = """
                import java.util.ArrayList;
                import java.util.HashSet;
                import java.util.List;
                import java.util.Set;

                public class DbLike {
                    private final Set<String> commitListeners = new HashSet<>();

                    public void add(String name) {
                        commitListeners.add(name);
                    }

                    public List<String> onCommit(boolean commit) {
                        Set<String> listeners;
                        synchronized (this) {
                            listeners = new HashSet<>(this.commitListeners);
                        }
                        List<String> out = new ArrayList<>();
                        for (String listener : listeners) {
                            out.add(commit ? "commit:" + listener : "rollback:" + listener);
                        }
                        return out;
                    }
                }
                """;

        Loader loader = compileToZipLoader("DbLike", source);
        String out = decompile("DbLike", loader);
        assertFalse(out, out.contains("???"));
        assertTrue(out, out.contains("for (String listener : listeners)"));

        // Recompile and verify runtime behavior.
        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve("DbLike.java");
        Files.writeString(src, out, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertEquals(0, compiler.run(null, null, null, "-proc:none", "-d", dir.toString(), src.toString()));

        try (URLClassLoader cl = new URLClassLoader(new URL[] { dir.toUri().toURL() })) {
            Class<?> cls = cl.loadClass("DbLike");
            Object instance = cls.getDeclaredConstructor().newInstance();
            Method add = cls.getMethod("add", String.class);
            add.invoke(instance, "a");
            Method onCommit = cls.getMethod("onCommit", boolean.class);
            @SuppressWarnings("unchecked")
            List<String> committed = (List<String>) onCommit.invoke(instance, true);
            assertEquals(List.of("commit:a"), committed);
            @SuppressWarnings("unchecked")
            List<String> rolledBack = (List<String>) onCommit.invoke(instance, false);
            assertEquals(List.of("rollback:a"), rolledBack);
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
