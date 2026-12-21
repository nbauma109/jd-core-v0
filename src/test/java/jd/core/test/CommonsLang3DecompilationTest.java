package jd.core.test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;

import org.jd.core.v1.api.loader.Loader;
import org.junit.Test;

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
    }
}
