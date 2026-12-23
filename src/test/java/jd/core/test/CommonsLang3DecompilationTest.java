package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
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
 * Verifies the decompiler fixes added for Apache Commons Lang 3.22.0 and covers their branches directly against the
 * dependency jar on the test classpath.
 */
public class CommonsLang3DecompilationTest extends AbstractTestCase {

    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Override
    protected boolean recompile() {
        return false;
    }

    private Loader lang3Loader() throws IOException {
        URL location = org.apache.commons.lang3.StringUtils.class.getProtectionDomain().getCodeSource().getLocation();
        try (InputStream in = location.openStream()) {
            return new CompositeLoader(in);
        }
    }

    @Test
    public void testLang3DecompilationShapes() throws IOException {
        Loader loader = lang3Loader();

        String fraction = decompile("org/apache/commons/lang3/math/Fraction", loader);
        assertTrue(fraction, fraction.contains("(double)this.numerator / this.denominator"));

        String arrayUtils = decompile("org/apache/commons/lang3/ArrayUtils", loader);
        assertTrue(arrayUtils, arrayUtils.contains("remove((Object)array, index)"));

        String randomUtils = decompile("org/apache/commons/lang3/RandomUtils", loader);
        assertTrue(randomUtils, randomUtils.contains("RandomUtils.SECURE_RANDOM_STRONG.get()"));

        String methodUtils = decompile("org/apache/commons/lang3/reflect/MethodUtils", loader);
        assertFalse(methodUtils, methodUtils.contains("lambda$toVarArgs$0"));

        String typeUtils = decompile("org/apache/commons/lang3/reflect/TypeUtils", loader);
        assertTrue(typeUtils, typeUtils.contains("new Type[] { Object.class }"));
        assertTrue(typeUtils, typeUtils.contains("AppendableJoiner.<Type>builder()"));

        String reflectionDiff = decompile("org/apache/commons/lang3/builder/ReflectionDiffBuilder", loader);
        assertTrue(reflectionDiff, reflectionDiff.contains("ReflectionDiffBuilder.<T>builder()"));
        assertTrue(reflectionDiff, reflectionDiff.contains("DiffBuilder.<T>builder()"));

        String atomicInit = decompile("org/apache/commons/lang3/concurrent/AtomicInitializer", loader);
        assertTrue(atomicInit, atomicInit.contains("return (I)new AtomicInitializer(getInitializer(), getCloser())"));

        String constructorUtils = decompile("org/apache/commons/lang3/reflect/ConstructorUtils", loader);
        assertTrue(constructorUtils, constructorUtils.contains("(Constructor<T>)ctor"));

        String streams = decompile("org/apache/commons/lang3/stream/Streams", loader);
        assertTrue(streams, streams.contains("of(stream).filter(clazz::isInstance)"));

        String threadUtils = decompile("org/apache/commons/lang3/ThreadUtils", loader);
        assertTrue(threadUtils, threadUtils.contains("(Predicate<Thread>)"));
        assertTrue(threadUtils, threadUtils.contains("(Predicate<ThreadGroup>)"));

        String dateUtils = decompile("org/apache/commons/lang3/time/DateUtils", loader);
        assertTrue(dateUtils, dateUtils.contains("Calendar start; Calendar end; switch (rangeStyle)"));

        String strBuilder = decompile("org/apache/commons/lang3/text/StrBuilder", loader);
        assertTrue(strBuilder, strBuilder.contains("else break;"));

        String strTokenizer = decompile("org/apache/commons/lang3/text/StrTokenizer", loader).replace("\r\n", "\n");
        assertTrue(strTokenizer, strTokenizer.contains("quoting = false;\n          pos += quoteLen;\n          continue;"));

        String randomStringUtils = decompile("org/apache/commons/lang3/RandomStringUtils", loader);
        assertTrue(randomStringUtils, randomStringUtils.contains("break;"));

        String stringUtils = decompile("org/apache/commons/lang3/StringUtils", loader);
        assertTrue(stringUtils, stringUtils.contains("splitWorker"));

        String timedSemaphore = decompile("org/apache/commons/lang3/concurrent/TimedSemaphore", loader);
        assertTrue(timedSemaphore, timedSemaphore.contains("(double)"));

        String enumUtils = decompile("org/apache/commons/lang3/EnumUtils", loader);
        assertTrue(enumUtils, enumUtils.contains("getEnumConstants()"));

        String charUtils = decompile("org/apache/commons/lang3/CharUtils", loader);
        assertTrue(charUtils, charUtils.contains("toChar"));

        String classUtils = decompile("org/apache/commons/lang3/ClassUtils", loader);
        assertTrue(classUtils, classUtils.contains("getClass"));
    }

    @Rule
    public TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void testCompiledEdgeCases() throws Exception {
        String source = """
                package edges;

                import java.util.List;
                import java.util.Objects;
                import java.util.function.Consumer;
                import java.util.function.Predicate;

                public class EdgeCases {
                    interface FnA {
                        void run(String value);
                    }

                    interface FnB {
                        void accept(Integer value);
                    }

                    interface TwoMethods {
                        void a();
                        void b();
                    }

                    static class Builder<T> {
                        static <T> Builder<T> create() {
                            return new Builder<>();
                        }
                        static Builder<String> plainCreate() {
                            return new Builder<>();
                        }
                        Builder<T> step() {
                            return this;
                        }
                    }

                    static void take(Builder<List<String>> b) {}
                    static void takeWild(Builder<?> b) {}
                    @SuppressWarnings("rawtypes")
                    static void takeRaw(Builder b) {}

                    static void useBuilders() {
                        take(Builder.<List<String>>create().step());
                        takeWild(Builder.create().step());
                        takeRaw(Builder.plainCreate().step());
                    }

                    static void arr(Object x) {}
                    static void arr(CharSequence[] x) {}
                    static void callArr(String[] s, int[] ints) {
                        arr(s);
                        arr(ints);
                    }

                    static Class<?>[] ternaryArray(boolean flag, Class<?>[] other) {
                        return flag ? other : new Class<?>[] { String.class };
                    }

                    static Class<?>[] ternaryArray2(boolean flag, Class<?>[] other) {
                        return flag ? other : new Class<?>[] { String.class, Integer.class };
                    }

                    static double divDouble(int a, int b) {
                        return (double) a / b;
                    }

                    static float divFloat(int a, int b) {
                        return (float) a / b;
                    }

                    static long mulLong(int a, int b) {
                        return (long) a * b;
                    }

                    static double mixedAdd(int a) {
                        return a + 1.0;
                    }

                    static int intAdd(int a, int b) {
                        return a + b;
                    }

                    static <T extends CharSequence> int lenNonNull(double pad, T value) {
                        return Objects.requireNonNull(value).length() + (int) pad;
                    }

                    static int nonNullInstance(T value) {
                        return Objects.requireNonNull(value).hashCode();
                    }

                    static class T {}

                    static void callOverload(Consumer<? super String> c) {}
                    static void callOverload(Predicate<? super String> p) {}

                    static <E> void callGenericOverload(Consumer<? super E> c) {}
                    static <E> void callGenericOverload(Predicate<? super E> p) {}

                    static void invokeOverloads() {
                        callOverload(s -> {});
                        callOverload(s -> true);
                    }

                    static <E> void invokeGenericOverloads() {
                        callGenericOverload(e -> {});
                        callGenericOverload(e -> true);
                    }

                    static void callPlain(FnA a) {}
                    static void callPlain(FnB b) {}
                    static void callTwo(TwoMethods t) {}
                    static void callTwo(Runnable r) {}
                    static void callMix(FnA a) {}
                    static void callMix(Consumer<String> b) {}

                    static void invokePlain() {
                        callPlain((FnA) s -> {});
                        callPlain((FnB) i -> {});
                        callTwo(() -> {});
                        callMix((FnA) s -> {});
                        callMix((Consumer<String>) s -> {});
                    }

                    static int switchAssign(int kind) {
                        int result;
                        switch (kind) {
                            case 1:
                                result = 10;
                                break;
                            case 2:
                                result = 20;
                                break;
                            default:
                                result = 30;
                                break;
                        }
                        return result;
                    }

                    static int switchLoopBreak(int[] values) {
                        int sum = 0;
                        for (int i = 0; i < values.length; i++) {
                            if (values[i] > 0) {
                                switch (values[i]) {
                                    case 1:
                                        sum += 1;
                                        break;
                                    default:
                                        sum += 2;
                                        break;
                                }
                            } else {
                                break;
                            }
                        }
                        return sum;
                    }
                }
                """;
        byte[] jar = compileToJar("edges/EdgeCases.java", source, "-g", "dbg");
        String output = decompile("edges/EdgeCases", new ZipLoader(new ByteArrayInputStream(jar)));
        assertTrue(output, output.contains("(double)a / b"));
        assertTrue(output, output.contains("(float)a / b"));
        assertTrue(output, output.contains("(long)a * b"));
        assertTrue(output, output.contains("requireNonNull(value).length()"));
        assertTrue(output, output.contains("return result;"));

        byte[] noDebugJar = compileToJar("edges/EdgeCases.java", source, "-g:none", "nodbg");
        String noDebugOutput = decompile("edges/EdgeCases", new ZipLoader(new ByteArrayInputStream(noDebugJar)));
        assertTrue(noDebugOutput, noDebugOutput.contains("(double)paramInt1 / paramInt2"));
    }

    private byte[] compileToJar(String relativePath, String source, String debugFlag, String folder) throws IOException {
        Path sources = temporary.newFolder(folder + "-sources").toPath();
        Path classes = temporary.newFolder(folder + "-classes").toPath();
        Path file = sources.resolve(relativePath);
        Files.createDirectories(file.getParent());
        Files.writeString(file, source, StandardCharsets.UTF_8);

        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertNotNull("A JDK is needed to compile the source", compiler);
        int status = compiler.run(null, null, null, debugFlag, "-proc:none", "-nowarn", "--release", "17", "-d", classes.toString(),
                file.toString());
        assertEquals(0, status);

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes); Stream<Path> files = Files.walk(classes)) {
            for (Path classFile : (Iterable<Path>) files.filter(Files::isRegularFile).sorted()::iterator) {
                zip.putNextEntry(new ZipEntry(classes.relativize(classFile).toString().replace('\\', '/')));
                zip.write(Files.readAllBytes(classFile));
                zip.closeEntry();
            }
        }
        return bytes.toByteArray();
    }
}
