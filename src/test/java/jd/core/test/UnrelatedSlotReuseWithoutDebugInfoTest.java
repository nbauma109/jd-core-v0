package jd.core.test;

import static org.junit.Assert.assertEquals;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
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
 * Regression test for issue #553: without debug info, a slot reused by locals of unrelated classes must give two
 * variables, and a variable reusing a slot in several blocks must be declared where all of them see it.
 */
public class UnrelatedSlotReuseWithoutDebugInfoTest extends AbstractTestCase {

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
    public void testSlotReusedByUnrelatedClasses() throws Exception {
        String source = """
                import java.util.List;

                public class UnrelatedSlots {
                    public static String run(List<String> texts, List<Integer> numbers) {
                        StringBuilder result = new StringBuilder();
                        for (int i = 0; i < texts.size(); i++) {
                            String text = texts.get(i);
                            result.append(text.length());
                        }
                        for (Integer number : numbers) {
                            result.append(number.intValue());
                        }
                        return result.toString();
                    }
                }
                """;

        assertSameResult("UnrelatedSlots", source, new Class<?>[] { java.util.List.class, java.util.List.class },
                java.util.List.of("ab", "c"), java.util.List.of(4, 5));
    }

    @Test
    public void testLoopVariableSlotSharedByBlocks() throws Exception {
        String source = """
                public class SharedLoopSlot {
                    public static int run(int[] columns, int count, boolean sorted) {
                        int[] indexes = new int[count];
                        if (sorted) {
                            int length = columns.length;
                            for (int i = 0; i < length; i++) {
                                int column = columns[i];
                                indexes[i] = column;
                            }
                            for (int i = length; i < count; i++) {
                                indexes[i] = i;
                            }
                        }
                        int result = 0;
                        for (int i = 0; i < count; i++) {
                            result = 10 * result + indexes[i];
                        }
                        return result;
                    }
                }
                """;

        assertSameResult("SharedLoopSlot", source, new Class<?>[] { int[].class, int.class, boolean.class },
                new int[] { 2, 1 }, 3, true);
    }

    @Test
    public void testSlotKeptAsOneVariableOrReusedByRelatedTypes() throws Exception {
        String source = """
                import java.util.ArrayList;
                import java.util.List;

                public class RelatedSlots {
                    public static String run(List<String> texts, List<Integer> numbers, List<?> anything, boolean flag) {
                        StringBuilder result = new StringBuilder();
                        if (flag) {
                            List<String> first = new ArrayList<>(texts);
                            result.append(first.size());
                        } else {
                            List<Integer> second = new ArrayList<>(numbers);
                            result.append(second.get(0).intValue());
                        }
                        {
                            List<?> names = anything;
                            result.append(names.size());
                        }
                        {
                            List<Integer> values = numbers;
                            result.append(values.size());
                        }
                        Object any = texts.get(0);
                        if (flag) {
                            any = new int[] { 1 };
                        }
                        result.append(any instanceof int[]);
                        String last = texts.get(0);
                        if (flag) {
                            last = null;
                        }
                        return result.append(last).toString();
                    }
                }
                """;

        assertSameResult("RelatedSlots", source,
                new Class<?>[] { java.util.List.class, java.util.List.class, java.util.List.class, boolean.class },
                java.util.List.of("ab"), java.util.List.of(4), java.util.List.of(), true);
    }

    @Test
    public void testSubclassAssignedInOneBranchWithEarlierValueReadInTheOther() throws Exception {
        String source = """
                public class BranchRead {
                    static class Table extends java.util.ArrayList<String> {
                        private static final long serialVersionUID = 1L;
                    }

                    public static int run(boolean flag) {
                        java.util.ArrayList<String> list = new java.util.ArrayList<>();
                        list.add("value");
                        if (flag) {
                            list = new Table();
                            return list.size();
                        } else {
                            return list.size();
                        }
                    }
                }
                """;

        assertSameResult("BranchRead", source, new Class<?>[] { boolean.class }, false);
    }

    private void assertSameResult(String name, String source, Class<?>[] types, Object... args) throws Exception {
        Path original = compile(name, source);
        String out = decompile(name, load(original));
        Path recompiled = compile(name, out);
        assertEquals("Behaviour changed:\n" + out, invoke(original, name, types, args),
                invoke(recompiled, name, types, args));
    }

    private Path compile(String name, String source) throws IOException {
        Path dir = tmp.newFolder().toPath();
        Path file = dir.resolve(name + ".java");
        Files.writeString(file, source, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertEquals("Compilation failed:\n" + source, 0,
                compiler.run(null, null, null, "-g:none", "-proc:none", "-d", dir.toString(), file.toString()));
        return dir;
    }

    private static Loader load(Path dir) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes);
                Stream<Path> files = Files.list(dir)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".class")).toList()) {
                zip.putNextEntry(new ZipEntry(file.getFileName().toString()));
                zip.write(Files.readAllBytes(file));
            }
        }
        return new ZipLoader(new ByteArrayInputStream(bytes.toByteArray()));
    }

    private static Object invoke(Path dir, String name, Class<?>[] types, Object[] args) throws Exception {
        try (URLClassLoader loader = new URLClassLoader(new URL[] { dir.toUri().toURL() }, null)) {
            return loader.loadClass(name).getMethod("run", types).invoke(null, args);
        }
    }
}
