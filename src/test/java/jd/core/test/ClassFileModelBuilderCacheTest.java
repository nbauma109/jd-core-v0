package jd.core.test;

import jd.core.model.classfile.ClassFile;
import jd.core.model.classfile.ClassFileModelBuilder;
import org.apache.bcel.Const;
import org.apache.bcel.generic.ClassGen;
import org.jd.core.v1.api.loader.Loader;
import org.junit.Test;

import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertNull;

public class ClassFileModelBuilderCacheTest {

    private static byte[] classBytes(String name, boolean isInterface, String... interfaces) {
        int flags = Const.ACC_PUBLIC | (isInterface ? Const.ACC_INTERFACE | Const.ACC_ABSTRACT : Const.ACC_SUPER);
        ClassGen classGen = new ClassGen(name, "java.lang.Object", "Fixture.java", flags, interfaces);
        classGen.setMajor(61);
        classGen.setMinor(0);
        if (!isInterface) {
            classGen.addEmptyConstructor(Const.ACC_PUBLIC);
        }
        return classGen.getJavaClass().getBytes();
    }

    @Test
    public void sharedAncestorsAndRepeatedDecompilationsDoNotReadTheClassAgain() throws Exception {
        Map<String, byte[]> entries = Map.of(
                "fixture/Parent", classBytes("fixture.Parent", true),
                "fixture/Left", classBytes("fixture.Left", true, "fixture.Parent"),
                "fixture/Right", classBytes("fixture.Right", true, "fixture.Parent"),
                "fixture/Child", classBytes("fixture.Child", false, "fixture.Left", "fixture.Right"));
        Map<String, Integer> reads = new HashMap<>();

        Loader loader = new Loader() {
            private String key(String name) {
                return name.endsWith(".class") ? name.substring(0, name.length() - 6) : name;
            }

            @Override
            public boolean canLoad(String name) {
                return entries.containsKey(key(name));
            }

            @Override
            public byte[] load(String name) {
                String key = key(name);
                reads.merge(key, 1, Integer::sum);
                return entries.get(key);
            }
        };

        ClassFile first = ClassFileModelBuilder.build(loader, "fixture/Child.class");
        ClassFile second = ClassFileModelBuilder.build(loader, "fixture/Child");
        assertNotSame(first, second);

        // JD-Core v1 uses the same deserializer and cache, but its own class model.
        org.jd.core.v1.model.classfile.ClassFile v1 = new org.jd.core.v1.service.deserializer.classfile.ClassFileDeserializer()
                .loadClassFile(loader, "fixture/Child");
        assertEquals("fixture/Child", v1.getInternalTypeName());

        ClassFile left = first.getSuperClassAndInterfaces().get("fixture/Left");
        ClassFile right = first.getSuperClassAndInterfaces().get("fixture/Right");
        ClassFile leftParent = left.getSuperClassAndInterfaces().get("fixture/Parent");
        ClassFile rightParent = right.getSuperClassAndInterfaces().get("fixture/Parent");
        assertEquals("fixture/Parent", leftParent.getThisClassName());
        assertEquals("fixture/Parent", rightParent.getThisClassName());
        assertNotSame(leftParent, rightParent);
        assertEquals(Map.of("fixture/Child", 1, "fixture/Left", 1, "fixture/Right", 1, "fixture/Parent", 1), reads);
    }

    private static class NestedFixture {
        private static class Child {
            private static class Grandchild {
            }
        }
    }

    @Test
    public void convertsV1InnerClassGraphWithoutReadingClassBytesAgain() throws Exception {
        String outer = NestedFixture.class.getName().replace('.', '/');
        String child = outer + "$Child";
        String grandchild = child + "$Grandchild";
        Map<String, byte[]> entries = new HashMap<>();
        Map<String, Integer> reads = new HashMap<>();
        for (String name : List.of(outer, child, grandchild)) {
            try (InputStream input = getClass().getResourceAsStream("/" + name + ".class")) {
                assertNotNull(input);
                entries.put(name + ".class", input.readAllBytes());
            }
        }
        Loader loader = new Loader() {
            @Override
            public boolean canLoad(String name) {
                return entries.containsKey(name);
            }

            @Override
            public byte[] load(String name) {
                reads.merge(name, 1, Integer::sum);
                return entries.get(name);
            }
        };

        new org.jd.core.v1.service.deserializer.classfile.ClassFileDeserializer()
                .loadClassFile(loader, outer + ".class");
        ClassFile legacy = ClassFileModelBuilder.build(loader, outer + ".class");
        assertEquals(1, legacy.getInnerClassFiles().size());
        ClassFile legacyChild = legacy.getInnerClassFiles().get(0);
        assertEquals(child, legacyChild.getThisClassName());
        assertSame(legacy, legacyChild.getOuterClass());
        assertEquals(1, legacyChild.getInnerClassFiles().size());
        ClassFile legacyGrandchild = legacyChild.getInnerClassFiles().get(0);
        assertEquals(grandchild, legacyGrandchild.getThisClassName());
        assertSame(legacyChild, legacyGrandchild.getOuterClass());
        assertEquals(Map.of(outer + ".class", 1, child + ".class", 1, grandchild + ".class", 1), reads);
    }

    @Test
    public void returnsNullWhenLoaderReportsClassExistsButReturnsNull() {
        Loader loader = new Loader() {
            @Override
            public boolean canLoad(String name) {
                return true;
            }

            @Override
            public byte[] load(String name) {
                return null;
            }
        };

        assertNull(ClassFileModelBuilder.build(loader, "fixture/Missing.class"));
    }
}
