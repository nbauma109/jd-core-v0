package jd.core.test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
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
 * Regression test for issue #547: an {@code instance.getClass()} argument
 * immediately followed by an {@code invokedynamic} method reference must not
 * be stripped as a synthetic {@code getClass(); pop} null check.
 */
public class MethodReferenceAfterGetClassTest extends AbstractTestCase {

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
    public void testMethodReferenceAfterGetClassArgument() throws Exception {
        String source = """
                import java.lang.reflect.Field;
                import java.lang.reflect.Modifier;
                import java.util.function.Predicate;

                public class TempDirLike {
                    public void injectInstanceFields(Object context, Object instance) {
                        injectFields(context, instance, instance.getClass(), TempDirLike::isNotStatic);
                    }

                    public void injectStaticFields(Object context, Class<?> testClass) {
                        injectFields(context, null, testClass, TempDirLike::isStatic);
                    }

                    private void injectFields(Object context, Object instance, Class<?> type, Predicate<Field> predicate) {
                    }

                    private static boolean isStatic(Field field) {
                        return Modifier.isStatic(field.getModifiers());
                    }

                    private static boolean isNotStatic(Field field) {
                        return !isStatic(field);
                    }

                    public String boundMethodRefAfterRealStatement(String s) {
                        System.out.println(s);
                        return apply(s::toUpperCase);
                    }

                    private String apply(java.util.function.Supplier<String> supplier) {
                        return supplier.get();
                    }
                }
                """;

        Loader loader = compileToZipLoader("TempDirLike", source);
        String out = decompile("TempDirLike", loader);
        assertFalse(out, out.contains("/* Error */"));
        assertTrue(out, out.contains("injectFields(context, instance, instance.getClass(), TempDirLike::isNotStatic);"));
        assertTrue(out, out.contains("injectFields(context, null, testClass, TempDirLike::isStatic);"));
        assertTrue(out, out.contains("System.out.println(s);"));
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
