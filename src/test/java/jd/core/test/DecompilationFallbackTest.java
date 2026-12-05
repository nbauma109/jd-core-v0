package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.stream.IntStream;

import org.apache.bcel.Const;
import org.apache.bcel.classfile.ClassParser;
import org.apache.commons.io.IOUtils;
import org.jd.core.v1.api.loader.Loader;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Test;

/** Constructs found while auditing JARs, whose methods used to be written as byte code or failed their class. */
public class DecompilationFallbackTest extends AbstractTestCase {

    private static final String PACKAGE = "jd/core/test/fallbacks/";
    private static final String JAVAC_JAR = "/decompilation-fallbacks-javac17.jar";

    @Test
    public void testSwitchExpressionWithThrowingDefault() throws Exception {
        assertDecompiles("ThrowingDefaultSwitch");
    }

    @Test
    public void testStringLiteralsAndArrayConstructorReferences() throws Exception {
        assertDecompiles("LiteralsAndArrayReferences");
    }

    @Test
    public void testReturnedTypeWithMoreTypeArguments() throws Exception {
        assertDecompiles("WildcardGatherer");
    }

    @Test
    public void testStringSwitchReusingLoopVariableSlots() throws Exception {
        assertDecompiles("ReusedSwitchSlots");
    }

    @Test
    public void testFinallyCopiedBeforeReturn() throws Exception {
        assertDecompiles("ReturnInFinally");
    }

    @Test
    public void testLambdaArgumentsCapturedWithoutLocalVariableEntry() throws Exception {
        assertDecompiles("CapturedLambdaArguments", "/decompilation-fallbacks-ecj17.jar");
    }

    @Test
    public void testTryWithResourcesOfEcj() throws Exception {
        assertDecompiles("EcjTryWithResources", "/decompilation-fallbacks-ecj17.jar");
    }

    @Test
    public void testTryWithResourcesInLambda() throws Exception {
        assertDecompiles("LambdaTryWithResources");
    }

    @Test
    public void testFailedConstructorDoesNotFailItsClass() throws Exception {
        String output;
        try (InputStream in = getClass().getResourceAsStream(JAVAC_JAR)) {
            Loader loader = withBrokenConstructor(new ZipLoader(in), PACKAGE + "FailedConstructor");
            output = decompile(PACKAGE + "FailedConstructor", loader, "17");
        }
        assertTrue(output, output.contains("// Byte code:"));
        assertTrue(output, output.contains("System.out.println();"));
        assertTrue(output, output.contains("int size = 3;"));
    }

    /** @return a loader of the class whose constructor taking a string first takes a value from the empty stack */
    private static Loader withBrokenConstructor(Loader loader, String internalName) throws IOException {
        byte[] bytes = loader.load(internalName);
        byte[] code = Arrays.stream(new ClassParser(new ByteArrayInputStream(bytes), internalName).parse().getMethods())
                .filter(method -> "<init>(Ljava/lang/String;)V".equals(method.getName() + method.getSignature()))
                .findFirst().orElseThrow().getCode().getCode();
        int start = IntStream.rangeClosed(0, bytes.length - code.length)
                .filter(i -> Arrays.equals(bytes, i, i + code.length, code, 0, code.length))
                .findFirst().orElseThrow();
        bytes[start] = (byte) Const.POP;
        return new Loader() {
            @Override
            public boolean canLoad(String name) {
                return loader.canLoad(name);
            }

            @Override
            public byte[] load(String name) throws IOException {
                return internalName.equals(name) ? bytes : loader.load(name);
            }
        };
    }

    private void assertDecompiles(String simpleName) throws Exception {
        assertDecompiles(simpleName, JAVAC_JAR);
    }

    private void assertDecompiles(String simpleName, String jar) throws Exception {
        String output = decompileFixture(simpleName, jar);
        assertFalse(output, output.contains("// Byte code:"));
        assertRealignedLineNumbers(PACKAGE + simpleName, output);
        assertEquals(IOUtils.toString(getClass().getResource("Fallback" + simpleName + ".txt"), StandardCharsets.UTF_8), output);
    }

    private String decompileFixture(String simpleName, String jar) throws IOException {
        try (InputStream in = getClass().getResourceAsStream(jar)) {
            return decompile(PACKAGE + simpleName, new ZipLoader(in), "17");
        }
    }
}
