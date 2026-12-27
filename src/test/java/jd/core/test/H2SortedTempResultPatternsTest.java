package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

import org.jd.core.v1.api.loader.Loader;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Reductions of H2 2.6.260's MVSortedTempResult, compiled without debug information like the H2 jar.
 */
public class H2SortedTempResultPatternsTest extends AbstractTestCase {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void typesOfTheSameSimpleNameAreNotBothImported() throws Exception {
        recompile("p/Main",
            source("a/DataType.java", "package a; public interface DataType {}"),
            source("b/DataType.java", "package b; public class DataType { public static int code(DataType t) { return 1; } }"),
            source("a/Value.java", "package a; public class Value implements DataType {}"),
            source("p/Main.java", """
                package p;
                public class Main {
                    a.DataType ordered;
                    public Object pick(boolean flag, a.Value value) {
                        a.DataType type;
                        if (flag) {
                            this.ordered = value;
                            type = value;
                        } else {
                            type = null;
                        }
                        int code = b.DataType.code(new b.DataType());
                        return type == null ? Integer.valueOf(code) : type;
                    }
                }
                """));
    }

    @Test
    public void siblingLoopsEachDeclareTheirVariable() throws Exception {
        recompile("p/Main",
            source("p/Main.java", """
                package p;
                public class Main {
                    Object[] types;
                    public void index(Object[] expressions, int[] indexes, int count, boolean distinct) {
                        if (!distinct && indexes == null) {
                            return;
                        }
                        int length;
                        Object[] result;
                        if (indexes != null) {
                            length = indexes.length;
                            result = new Object[length];
                            for (int i = 0; i < length; i++) {
                                result[i] = expressions[indexes[i]].getClass();
                            }
                        } else {
                            length = count;
                            result = new Object[length];
                            for (int i = 0; i < length; i++) {
                                result[i] = expressions[i].getClass();
                            }
                        }
                        this.types = result;
                    }
                }
                """));
    }

    @Test
    public void counterReadAfterTheSiblingLoopIsDeclared() throws Exception {
        recompile("p/Main",
            source("p/Main.java", """
                package p;
                public class Main {
                    int total;
                    public void index(int[] values, boolean flag, int length) {
                        if (flag) {
                            for (int i = 0; i < length; i++) {
                                this.total += values[i];
                            }
                        } else {
                            int i;
                            for (i = 0; i < values.length; i++) {
                                this.total -= values[i];
                            }
                            this.total *= i;
                        }
                        this.total++;
                    }
                }
                """));
    }

    @Test
    public void siblingLoopWithTwoVariablesDeclaresThem() throws Exception {
        recompile("p/Main",
            source("p/Main.java", """
                package p;
                public class Main {
                    int total;
                    public void index(int[] values, boolean flag, int length) {
                        if (flag) {
                            for (int i = 0; i < length; i++) {
                                this.total += values[i];
                            }
                        } else {
                            for (int i = 0, step = length; i < values.length; i += step) {
                                this.total -= values[i];
                            }
                        }
                        this.total++;
                    }
                }
                """));
    }

    @Test
    public void siblingLoopsWithAWideUpdateDeclareTheirVariable() throws Exception {
        recompile("p/Main",
            source("p/Main.java", """
                package p;
                public class Main {
                    int total;
                    public void index(int[] values, boolean flag, int length) {
                        if (flag) {
                            for (int i = 0; i < length; i += 1000) {
                                this.total += values[i];
                            }
                        } else {
                            for (int i = 0; i < values.length; i += 1000) {
                                this.total -= values[i];
                            }
                        }
                        this.total++;
                    }
                }
                """));
    }

    private record Source(String name, String code) {
    }

    private static Source source(String name, String code) {
        return new Source(name, code);
    }

    private void recompile(String internalName, Source... sources) throws IOException {
        Path classes = tmp.newFolder("classes").toPath();
        List<Path> paths = new ArrayList<>();
        for (Source source : sources) {
            Path path = tmp.getRoot().toPath().resolve("src").resolve(source.name());
            Files.createDirectories(path.getParent());
            paths.add(Files.writeString(path, source.code()));
        }
        compile(classes, classes, paths);

        Map<String, byte[]> classFiles = new HashMap<>();
        try (Stream<Path> files = Files.walk(classes)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                classFiles.put(classes.relativize(file).toString().replace('\\', '/'), Files.readAllBytes(file));
            }
        }
        Loader loader = new Loader() {
            @Override
            public boolean canLoad(String name) {
                return classFiles.containsKey(name);
            }

            @Override
            public byte[] load(String name) {
                return classFiles.get(name);
            }
        };

        String output = decompile(internalName, loader, "17");
        Path decompiled = tmp.newFolder("decompiled").toPath().resolve("Main.java");
        Files.writeString(decompiled, output, StandardCharsets.UTF_8);
        compile(tmp.newFolder("recompiled").toPath(), classes, List.of(decompiled), output);
    }

    private static void compile(Path target, Path classpath, List<Path> sources) {
        compile(target, classpath, sources, "fixture");
    }

    private static void compile(Path target, Path classpath, List<Path> sources, String message) {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertNotNull(compiler);
        List<String> arguments = new ArrayList<>(List.of("--release", "17", "-g:none", "-proc:none",
            "-classpath", classpath.toString(), "-d", target.toString()));
        sources.forEach(path -> arguments.add(path.toString()));
        assertEquals(message, 0, compiler.run(null, null, null, arguments.toArray(String[]::new)));
    }

    @Override
    protected boolean recompile() {
        // AbstractTestCase recompiles without the types generated here
        return false;
    }
}
