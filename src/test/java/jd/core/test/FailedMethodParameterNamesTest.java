package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.tools.ToolProvider;

import org.apache.bcel.classfile.ClassParser;
import org.apache.bcel.classfile.JavaClass;
import org.apache.bcel.classfile.Method;
import org.apache.bcel.generic.ClassGen;
import org.apache.bcel.generic.InstructionConst;
import org.apache.bcel.generic.MethodGen;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * The parameters of a method which failed to decompile take the same names as in a method which did not, so that the body
 * of the latter can be moved into the former.
 */
public class FailedMethodParameterNamesTest extends AbstractTestCase {

    private static final String SOURCE = """
            public class Failing {
                static void first(String a, int b, long c, int[] d, int e) {
                }

                void second(Object a, Object b, double c, Failing d) {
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
    public void testParameterNamesOfFailedMethods() throws Exception {
        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve("Failing.java");
        Files.writeString(src, SOURCE, StandardCharsets.UTF_8);
        // without -g, as the names are then generated
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null, "-proc:none", "-d", dir.toString(),
                src.toString()));
        byte[] compiled = Files.readAllBytes(dir.resolve("Failing.class"));

        String working = decompile("Failing", loader(compiled));
        String failing = decompile("Failing", loader(breakMethods(compiled)));

        assertTrue(failing, failing.contains("/* Error */"));
        for (String signature : List.of(
                "static void first(String paramString, int paramInt1, long paramLong, int[] paramArrayOfInt, int paramInt2)",
                "void second(Object paramObject1, Object paramObject2, double paramDouble, Failing paramFailing)")) {
            assertTrue(working, working.contains(signature));
            assertTrue(failing, failing.contains(signature));
        }
    }

    /** Pops the empty stack at the start of each method, which the analysis cannot follow. */
    private static byte[] breakMethods(byte[] classFile) throws IOException {
        JavaClass javaClass = new ClassParser(new ByteArrayInputStream(classFile), "Failing.class").parse();
        ClassGen classGen = new ClassGen(javaClass);
        for (Method method : javaClass.getMethods()) {
            if (!"<init>".equals(method.getName())) {
                MethodGen methodGen = new MethodGen(method, javaClass.getClassName(), classGen.getConstantPool());
                methodGen.getInstructionList().insert(InstructionConst.POP);
                methodGen.setMaxStack();
                // BCEL writes a table of its own, with names such as arg0
                methodGen.removeLocalVariables();
                classGen.replaceMethod(method, methodGen.getMethod());
            }
        }
        return classGen.getJavaClass().getBytes();
    }

    private static ZipLoader loader(byte[] classFile) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("Failing.class"));
            zip.write(classFile);
            zip.closeEntry();
        }
        return new ZipLoader(new ByteArrayInputStream(bytes.toByteArray()));
    }
}
