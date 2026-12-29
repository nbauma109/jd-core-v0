package jd.core.test;

import jd.core.model.classfile.ClassFile;
import jd.core.model.classfile.LocalVariables;
import jd.core.model.instruction.bytecode.instruction.PatternSwitchSelector;
import jd.core.model.instruction.fast.instruction.FastSwitch;
import jd.core.process.analyzer.classfile.reconstructor.PatternSwitchReconstructor;
import jd.core.process.analyzer.classfile.visitor.ReplaceRedundantCastVisitor;
import jd.core.process.deserializer.ClassFileDeserializer;
import org.apache.bcel.Const;
import org.apache.bcel.generic.ClassGen;
import org.jd.core.v1.api.loader.Loader;
import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class SharedClassReaderFallbackTest {

    private static final byte[] SAMPLE_CLASS = createSampleClass();

    private static byte[] createSampleClass() {
        ClassGen classGen = new ClassGen("fixture.Sample", "java.lang.Object", "Sample.java",
                Const.ACC_PUBLIC | Const.ACC_SUPER, new String[0]);
        classGen.setMajor(61);
        classGen.setMinor(0);
        classGen.addEmptyConstructor(Const.ACC_PUBLIC);
        return classGen.getJavaClass().getBytes();
    }

    private static Loader sampleOnlyLoader(boolean reportMissingAsPresent) {
        return new Loader() {
            @Override
            public boolean canLoad(String entry) {
                return entry.equals("fixture/Sample.class") || reportMissingAsPresent;
            }

            @Override
            public byte[] load(String entry) {
                return entry.equals("fixture/Sample.class") ? SAMPLE_CLASS : null;
            }
        };
    }

    private static ClassFile deserializeSample(Loader loader) {
        return ClassFileDeserializer.deserialize(loader, "fixture/Sample.class");
    }

    @Test
    public void patternSwitchCoversSelectorReturnsFalseWhenClassBytesAreNull() throws Exception {
        ClassFile classFile = deserializeSample(sampleOnlyLoader(true));
        Method coversSelector = PatternSwitchReconstructor.class.getDeclaredMethod(
                "coversSelector", ClassFile.class, String.class, PatternSwitchSelector.class, FastSwitch.Pair[].class);
        coversSelector.setAccessible(true);

        boolean result = (boolean) coversSelector.invoke(
                null, classFile, "Lfixture/Missing;", null, new FastSwitch.Pair[0]);
        assertFalse(result);
    }

    @Test
    public void replaceRedundantCastSystemResourceLoaderAndFallbackPaths() throws Exception {
        Field loaderField = ReplaceRedundantCastVisitor.class.getDeclaredField("SYSTEM_RESOURCE_LOADER");
        loaderField.setAccessible(true);
        Loader systemLoader = (Loader) loaderField.get(null);

        assertTrue(systemLoader.canLoad("java/lang/String.class"));
        assertFalse(systemLoader.canLoad("fixture/NoSuchClassForTest.class"));
        assertNotNull(systemLoader.load("java/lang/String.class"));
        assertNull(systemLoader.load("fixture/NoSuchClassForTest.class"));

        Method loadClass = ReplaceRedundantCastVisitor.class.getDeclaredMethod("loadClass", String.class);
        loadClass.setAccessible(true);

        ClassFile fallbackClassFile = deserializeSample(sampleOnlyLoader(false));
        ReplaceRedundantCastVisitor withFallback = new ReplaceRedundantCastVisitor(
                fallbackClassFile, new LocalVariables(), fallbackClassFile.getMethods()[0]);
        assertNotNull(loadClass.invoke(withFallback, "java/lang/String.class"));
        assertNotNull(loadClass.invoke(withFallback, "fixture/Sample.class"));

        ClassFile nullBytesClassFile = deserializeSample(sampleOnlyLoader(true));
        ReplaceRedundantCastVisitor withNullBytes = new ReplaceRedundantCastVisitor(
                nullBytesClassFile, new LocalVariables(), nullBytesClassFile.getMethods()[0]);
        assertNull(loadClass.invoke(withNullBytes, "fixture/Missing.class"));

        Method collectOverloads = ReplaceRedundantCastVisitor.class.getDeclaredMethod(
                "collectOverloads", String.class, String.class, int.class, Set.class, Set.class);
        collectOverloads.setAccessible(true);

        Set<String> erasures = new HashSet<>();
        collectOverloads.invoke(withNullBytes, "fixture/Missing", "foo", 0, new HashSet<>(), erasures);
        assertEquals(Set.of("?", "??"), erasures);
    }
}
