package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.tools.ToolProvider;

import org.apache.bcel.Const;
import org.apache.bcel.generic.ClassGen;
import org.apache.bcel.generic.ConstantPoolGen;
import org.apache.bcel.generic.FieldGen;
import org.apache.bcel.generic.InstructionConst;
import org.apache.bcel.generic.InstructionFactory;
import org.apache.bcel.generic.InstructionList;
import org.apache.bcel.generic.MethodGen;
import org.apache.bcel.generic.Type;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import jd.core.preferences.Preferences;
import jd.core.printer.PrinterImpl;
import jd.core.process.DecompilerImpl;

/** Covers legacy declarations, including discarded values, class literals and array initializers. */
public class LegacyBasicDeclarationsTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void originalFixture() throws Exception {
        // From nbauma109/jd-core@e2e4ce4, src/test/resources/zip/data-java-jdk-1.3.1.zip.
        assertRecompiles("/basic-declarations-jdk1.3.1-original.jar", "declarations(int i)");
    }

    @Test
    public void updatedFixture() throws Exception {
        // From nbauma109/jd-core@85f35bb, same archive: declarations has an additional long parameter.
        assertRecompiles("/basic-declarations-jdk1.3.1.jar", "declarations(int i, long long12)");
    }

    @Test
    public void harmonyFixture() throws Exception {
        // From nbauma109/jd-core@e2e4ce4, src/test/resources/zip/data-java-harmony-jdk-r533500.zip.
        for (boolean realign : new boolean[] {false, true}) {
            String output = assertRecompiles("/basic-declarations-harmony.jar", "declarations(int i)", realign);
            assertTrue(output, output.contains("doSomething(String.class, new String[]"));
            assertTrue(output, output.contains("= String.class;"));
            assertTrue(output, output.contains("= 50 / (25 + (i = 789));"));
        }
    }

    @Test
    public void discardedValueDoesNotShadowNames() throws Exception {
        ClassGen cg = new ClassGen("org.jd.core.test.Basic", "java.lang.Object", "Basic.java",
                Const.ACC_PUBLIC | Const.ACC_SUPER, new String[0]);
        cg.setMajor(Const.MAJOR_1_3);
        cg.setMinor(0);
        ConstantPoolGen cp = cg.getConstantPool();
        cg.addField(new FieldGen(Const.ACC_STATIC, Type.INT, "discardedValue3$", cp).getField());
        InstructionList code = new InstructionList();
        code.append(InstructionConst.ICONST_1);
        code.append(InstructionConst.ILOAD_0);
        code.append(InstructionConst.IDIV);
        code.append(InstructionConst.POP);
        code.append(InstructionConst.ILOAD_0);
        code.append(new InstructionFactory(cg).createGetStatic(cg.getClassName(), "discardedValue3$", Type.INT));
        code.append(InstructionConst.IADD);
        code.append(InstructionConst.IRETURN);
        MethodGen method = new MethodGen(Const.ACC_PUBLIC | Const.ACC_STATIC, Type.INT, new Type[] {Type.INT},
                new String[] {"discardedValue3"}, "discarded", cg.getClassName(), code, cp);
        method.setMaxStack();
        method.setMaxLocals();
        cg.addMethod(method.getMethod());
        code.dispose();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("org/jd/core/test/Basic.class"));
            zip.write(cg.getJavaClass().getBytes());
            zip.closeEntry();
        }
        try (InputStream input = new ByteArrayInputStream(bytes.toByteArray())) {
            String output = assertRecompiles(input, "discarded(int discardedValue3)", false);
            assertTrue(output, output.contains("int discardedValue3$$ = 1 / discardedValue3;"));
            assertTrue(output, output.contains("return discardedValue3 + discardedValue3$;"));
        }
    }

    private void assertRecompiles(String resource, String signature) throws Exception {
        assertRecompiles(resource, signature, true);
    }

    private String assertRecompiles(String resource, String signature, boolean realign) throws Exception {
        try (InputStream input = getClass().getResourceAsStream(resource)) {
            assertNotNull(resource, input);
            return assertRecompiles(input, signature, realign);
        }
    }

    private String assertRecompiles(InputStream input, String signature, boolean realign) throws Exception {
        Preferences preferences = new Preferences();
        preferences.setRealignmentLineNumber(realign);
        preferences.setShowLineNumbers(false);
        preferences.setWriteMetaData(false);
        String output = new PrinterImpl(preferences).buildDecompiledOutput(new ZipLoader(input),
                "org/jd/core/test/Basic", preferences, new DecompilerImpl());
        assertTrue(output, output.contains(signature));
        Path dir = tmp.newFolder().toPath();
        Path file = dir.resolve("Basic.java");
        Files.writeString(file, output, StandardCharsets.UTF_8);
        assertEquals(output, 0, ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "--release", "8", "-proc:none", "-d", dir.toString(), file.toString()));
        return output;
    }
}
