package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.tools.ToolProvider;

import org.apache.bcel.classfile.ClassParser;
import org.apache.bcel.classfile.Constant;
import org.apache.bcel.classfile.ConstantUtf8;
import org.apache.bcel.classfile.JavaClass;
import org.eclipse.jdt.core.compiler.batch.BatchCompiler;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** The captured variables which ECJ's instance initializers read from the constructor parameters. */
public class EcjCapturedParameterTest extends AbstractTestCase {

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
    public void testCapturesReadByArrayAccessesAndConditions() throws Exception {
        Path classes = compile("Elements", "-g", """
                public class Elements {
                    Thread read(String[] names, int index) {
                        return new Thread() {{ setName(names[index]); }};
                    }

                    Thread write(int[] sink, int slot) {
                        return new Thread() {{ sink[slot] = 1; }};
                    }

                    Thread choose(boolean upper) {
                        return new Thread() {{ setPriority(upper ? 2 : 1); }};
                    }
                }
                """);

        String output = decompileAndRecompile("Elements", classes);

        assertTrue(output, output.contains("setName(names[index]);"));
        assertTrue(output, output.contains("sink[slot] = 1;"));
        assertTrue(output, output.contains("upper ? 2 : 1"));
    }

    /**
     * Source code cannot declare the overlap itself, so the captured loop local is given the name of the earlier local
     * in the compiled class, as ECJ does for two distinct slots.
     */
    @Test
    public void testCapturedVariableRenamedAfterTheNewInstruction() throws Exception {
        Path classes = compile("Renamed", "-g", """
                public class Renamed {
                    public static void run(int[] values, boolean flag, Thread[] sink) {
                        if (flag) {
                            int i = values.length - 1;
                            do {
                                i--;
                            } while (i >= 0);
                            for (int j = 0; j < values.length; j++) {
                                final int k = values[j];
                                new Thread() {{ setPriority(k); }}.start();
                            }
                        }
                    }
                }
                """);
        Path classFile = classes.resolve("Renamed.class");
        JavaClass javaClass = new ClassParser(classFile.toString()).parse();
        Constant[] constants = javaClass.getConstantPool().getConstantPool();
        for (int i = 0; i < constants.length; i++) {
            if (constants[i] instanceof ConstantUtf8 utf8 && "k".equals(utf8.getBytes())) {
                constants[i] = new ConstantUtf8("i");
            }
        }
        javaClass.dump(classFile.toFile());

        String output = decompileAndRecompile("Renamed", classes);

        assertTrue(output, output.contains("int i2 = "));
        assertTrue(output, output.contains("setPriority(i2);"));
    }

    @Test
    public void testNestedCaptureWithoutDebugInformation() throws Exception {
        Path classes = compile("Nested", "-g:none", """
                public class Nested {
                    Thread create(int size) {
                        return new Thread() {
                            @Override
                            public void run() {
                                new Thread() {{ setPriority(size); }}.start();
                            }
                        };
                    }
                }
                """);

        String output = decompileAndRecompile("Nested", classes);

        assertTrue(output, output.contains("setPriority(paramInt);"));
    }

    private Path compile(String className, String debug, String source) throws IOException {
        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve(className + ".java");
        Files.writeString(src, source, StandardCharsets.UTF_8);
        StringWriter errors = new StringWriter();
        assertTrue(errors.toString(), BatchCompiler.compile(
                new String[] {"-17", debug, "-proc:none", "-nowarn", "-d", dir.toString(), src.toString()},
                new PrintWriter(errors), new PrintWriter(errors), null));
        return dir;
    }

    private String decompileAndRecompile(String className, Path classes) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos);
                Stream<Path> files = Files.walk(classes)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".class")).toList()) {
                zos.putNextEntry(new ZipEntry(classes.relativize(p).toString().replace('\\', '/')));
                Files.copy(p, zos);
                zos.closeEntry();
            }
        }
        String output = decompile(className, new ZipLoader(new ByteArrayInputStream(baos.toByteArray())));
        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve(className + ".java");
        Files.writeString(src, output, StandardCharsets.UTF_8);
        assertEquals(output, 0, ToolProvider.getSystemJavaCompiler()
                .run(null, null, null, "-proc:none", "-d", dir.toString(), src.toString()));
        return output;
    }
}
