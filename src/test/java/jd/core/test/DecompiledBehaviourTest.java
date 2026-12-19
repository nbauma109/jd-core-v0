package jd.core.test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * A decompiled class which compiles may still do something else than the original: the source of the class is compiled
 * and run here, and what its methods return is compared with the original class.
 */
public class DecompiledBehaviourTest extends AbstractTestCase {
    @Rule
    public TemporaryFolder temporary = new TemporaryFolder();

    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Test
    public void caseWhichLeavesTheSwitchAfterAnIfWhichReturns() throws Exception {
        Class<?> original = SwitchCaseBreakAfterReturningIf.class;
        Class<?> decompiled = decompileCompileAndLoad(original);
        Method originalMethod = method(original, "quote");
        Method decompiledMethod = method(decompiled, "quote");
        Object[] modes = decompiled.getDeclaredClasses()[0].getEnumConstants();
        int compared = 0;

        for (Object mode : original.getDeclaredClasses()[0].getEnumConstants()) {
            Object decompiledMode = modes[((Enum<?>) mode).ordinal()];
            for (String value : new String[] { "", "abc", "#x", "a b", "\"" }) {
                for (boolean newRecord : new boolean[] { false, true }) {
                    StringBuilder expected = new StringBuilder();
                    StringBuilder actual = new StringBuilder();
                    originalMethod.invoke(null, mode, value, newRecord, expected);
                    decompiledMethod.invoke(null, decompiledMode, value, newRecord, actual);
                    assertEquals(mode + " '" + value + "' " + newRecord, expected.toString(), actual.toString());
                    compared++;
                }
            }
        }
        assertTrue(compared > 0);
    }

    /**
     * The decompiled source of this method used to loop for ever on a malformed escape, as the code of the 'catch'
     * which falls through was written in an 'else' branch.
     */
    @Test(timeout = 20_000)
    public void catchFallingThroughAfterTryEndingWithContinue() throws Exception {
        // ECJ compiles the loop to another bytecode shape
        assumeTrue("javac".equals(System.getProperty("test.compiler", "javac")));
        Class<?> original = ContinueAtEndOfTryBeforeFallThrough.class;
        Method decompiledMethod = method(decompileCompileAndLoad(original), "decodeUrl");
        Method originalMethod = method(original, "decodeUrl");

        for (String url : new String[] { "abc", "a%41b", "%zz", "%4", "a%zzb%41%", "%e2%82%ac%", "100%" }) {
            assertEquals(url, originalMethod.invoke(null, url), callWithin(5, () -> decompiledMethod.invoke(null, url)));
        }
    }

    /** Runs the call in a daemon thread, which a call that never returns cannot keep alive after the tests. */
    private static Object callWithin(int seconds, Callable<Object> call) throws Exception {
        FutureTask<Object> task = new FutureTask<>(call);
        Thread thread = new Thread(task, "decompiled-call");
        thread.setDaemon(true);
        thread.start();
        try {
            return task.get(seconds, TimeUnit.SECONDS);
        } catch (java.util.concurrent.TimeoutException e) {
            throw new AssertionError("The decompiled method does not return within " + seconds + " s", e);
        }
    }

    @Test
    public void operatorsOfCommonsCodec() throws Exception {
        Class<?> original = CodecPatterns.class;
        Class<?> decompiled = decompileCompileAndLoad(original);

        assertEquals(method(original, "compoundAssignmentOperand").invoke(null, new byte[] { 1, 2, 3 }, 0, 0x01020304),
                method(decompiled, "compoundAssignmentOperand").invoke(null, new byte[] { 1, 2, 3 }, 0, 0x01020304));
        assertEquals(method(original, "booleanArrayElement").invoke(null),
                method(decompiled, "booleanArrayElement").invoke(null));
        byte[] bytes = { 5, 12, -3, 30, 7, 25 };
        for (boolean strict : new boolean[] { false, true }) {
            assertEquals(method(original, "sameSlotsAfterTheEndOfVariables").invoke(null, bytes, strict),
                    method(decompiled, "sameSlotsAfterTheEndOfVariables").invoke(null, bytes, strict));
        }
    }

    @Test
    public void orConditionsBeforeElse() throws Exception {
        Class<?> decompiled = decompileCompileAndLoad(OrConditionsBeforeElse.class);
        Method original = method(OrConditionsBeforeElse.class, "handle");
        Method rebuilt = method(decompiled, "handle");

        for (String value : new String[] { "TION", "TIA", "TCH", "TH", "TTH", "THOMAS", "VAN THX", "SCHTH", "TD", "TX", "ATOM", "T" }) {
            for (int index : new int[] { 0, 1, 2 }) {
                StringBuilder expected = new StringBuilder();
                StringBuilder actual = new StringBuilder();
                assertEquals(value + index, original.invoke(null, value, expected, index), rebuilt.invoke(null, value, actual, index));
                assertEquals(value + index, expected.toString(), actual.toString());
            }
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    public void lambdaWithLoopAndTests() throws Exception {
        Class<?> decompiled = decompileCompileAndLoad(LambdaWithLoopAndTests.class);
        java.util.Comparator<CharSequence> rebuilt = (java.util.Comparator<CharSequence>) decompiled.getField("COMPARATOR").get(null);
        String[] values = { "", "a", "ab", "b", "abc", "abd", "xyz", "a" };

        for (String first : values) {
            for (String second : values) {
                assertEquals(first + "/" + second, Integer.signum(LambdaWithLoopAndTests.COMPARATOR.compare(first, second)),
                        Integer.signum(rebuilt.compare(first, second)));
            }
        }
    }

    @Test
    public void continueInTryOfIf() throws Exception {
        Class<?> decompiled = decompileCompileAndLoad(ContinueInTryOfIf.class);
        Method original = method(ContinueInTryOfIf.class, "decode");
        Method rebuilt = method(decompiled, "decode");

        for (String value : new String[] { "abc", "a=3Db", "a=\r\nb", "1+1=3D2", "=41=42", "=0D=0A", "" }) {
            assertArrayEquals(value, (byte[]) original.invoke(null, (Object) value.getBytes()), (byte[]) rebuilt.invoke(null, (Object) value.getBytes()));
        }
    }

    @Test
    public void integerConstantWhichIsNotACharacter() throws Exception {
        Class<?> decompiled = decompileCompileAndLoad(IntegerConstantInTernary.class);

        for (String name : new String[] { "characterOrMinusTwo", "characterOrOutOfByteRange", "characterOrLargeChar" }) {
            for (Character value : new Character[] { null, 'x', '\ufffe' }) {
                assertEquals(name + " " + value, method(IntegerConstantInTernary.class, name).invoke(null, value),
                        method(decompiled, name).invoke(null, value));
            }
        }
    }

    @Test
    public void conditionalOfDifferentWrappersKeepsItsType() throws Exception {
        Class<?> decompiled = decompileCompileAndLoad(ConditionalOfDifferentWrappers.class);

        for (String value : new String[] { "12", "1.5", "0" }) {
            Object expected = method(ConditionalOfDifferentWrappers.class, "number").invoke(null, value);
            Object rebuilt = method(decompiled, "number").invoke(null, value);
            assertEquals(value, expected.getClass(), rebuilt.getClass());
            assertEquals(value, expected, rebuilt);
        }
    }

    @Test
    public void conditionalWithALambdaKeepsItsTest() throws Exception {
        Class<?> decompiled = decompileCompileAndLoad(ConditionalWithALambda.class);
        java.util.function.BiFunction<String, Boolean, String> given = (name, required) -> "given " + name;

        for (java.util.function.BiFunction<String, Boolean, String> function : java.util.Arrays.<java.util.function.BiFunction<String, Boolean, String>>asList(given, null)) {
            Object original = ConditionalWithALambda.create(function);
            Object rebuilt = method(decompiled, "create").invoke(null, function);
            for (boolean required : new boolean[] { true, false }) {
                assertEquals(String.valueOf(function), method(ConditionalWithALambda.class, "format").invoke(original, "name", required),
                        method(decompiled, "format").invoke(rebuilt, "name", required));
            }
        }
    }

    private static Method method(Class<?> type, String name) {
        for (Method method : type.getDeclaredMethods()) {
            if (method.getName().equals(name)) {
                method.setAccessible(true);
                return method;
            }
        }
        throw new IllegalArgumentException(name);
    }

    /** @return the class compiled from the source which the decompiler writes for the original one */
    private Class<?> decompileCompileAndLoad(Class<?> original) throws Exception {
        String internalName = original.getName().replace('.', '/');
        String source = decompile(internalName, "17");
        Path sources = temporary.newFolder("sources").toPath();
        Path classes = temporary.newFolder("classes").toPath();
        Path file = sources.resolve(internalName + ".java");
        Files.createDirectories(file.getParent());
        Files.writeString(file, source, StandardCharsets.UTF_8);

        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertNotNull("A JDK is needed to compile the decompiled sources", compiler);
        List<String> arguments = new ArrayList<>(List.of("-proc:none", "-nowarn", "-d", classes.toString(), file.toString()));
        int status = compiler.run(null, null, null, arguments.toArray(String[]::new));
        assertEquals("The decompiled source does not compile:\n" + source, 0, status);
        // The decompiled class first, then the JDK: not the original, which has the same name
        URLClassLoader loader = new URLClassLoader(new URL[] { classes.toUri().toURL() }, ClassLoader.getPlatformClassLoader());
        return Class.forName(original.getName(), true, loader);
    }
}
