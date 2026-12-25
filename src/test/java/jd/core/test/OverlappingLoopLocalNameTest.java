package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

import org.apache.bcel.classfile.ClassParser;
import org.apache.bcel.classfile.Constant;
import org.apache.bcel.classfile.ConstantUtf8;
import org.apache.bcel.classfile.JavaClass;
import org.jd.core.v1.api.loader.Loader;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Regression test for issue #551: a {@code for}-loop local variable whose
 * name and type collide with an earlier hoisted local in an overlapping scope
 * must be renamed so the decompiled source recompiles without
 * {@code Duplicate local variable} errors.
 */
public class OverlappingLoopLocalNameTest extends AbstractTestCase {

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
    public void testOverlappingDoWhileAndForLoopSameName() throws Exception {
        String source = """
                public class LoopOverlapLike {
                    public static int sum(int[] values, boolean flag) {
                        int total = 0;
                        if (flag && values.length > 0) {
                            int i = values.length - 1;
                            do {
                                total += values[i];
                                i--;
                            } while (i >= 0);
                            if (total > 0) {
                                total += 1;
                            }
                            for (int j = 0; j < values.length; j++) {
                                total += values[j];
                            }
                        }
                        return total;
                    }

                    public static int sameNameReuse(int[] values, boolean flag) {
                        int total = 0;
                        if (flag) {
                            int i = values.length - 1;
                            while (i >= 0) {
                                total += values[i--];
                            }
                            for (int i2 = 0, n = values.length; i2 < n; i2++) {
                                total += values[i2];
                            }
                        }
                        return total;
                    }
                }
                """;

        // Also exercise the exact FastInstructionListBuilder renaming logic directly
        // with two distinct LocalVariable slots sharing the same name and signature.
        Loader loader = compileToZipLoader("LoopOverlapLike", source);
        String out = decompile("LoopOverlapLike", loader);
        assertTrue(out, out.contains("sum("));

        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve("LoopOverlapLike.java");
        Files.writeString(src, out, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertEquals(0, compiler.run(null, null, null, "-proc:none", "-d", dir.toString(), src.toString()));

        try (URLClassLoader cl = new URLClassLoader(new URL[] { dir.toUri().toURL() })) {
            Class<?> cls = cl.loadClass("LoopOverlapLike");
            Method sum = cls.getMethod("sum", int[].class, boolean.class);
            assertEquals(13, sum.invoke(null, new int[] { 1, 2, 3 }, true));
        }
    }

    @Test
    public void testRenameConflictingForLoopSameSignatureDifferentSlot() throws Exception {
        Loader loader = compileToZipLoader("Dummy", "public class Dummy { void m() {} }");
        jd.core.model.classfile.ClassFile cf = jd.core.process.deserializer.ClassFileDeserializer.deserialize(loader, "Dummy");
        jd.core.model.classfile.ConstantPool cp = cf.getConstantPool();
        int nameIdx = cp.addConstantUtf8("i");
        int sigIdx = cp.addConstantUtf8("I");

        jd.core.model.classfile.LocalVariable outer =
                new jd.core.model.classfile.LocalVariable(0, 50, nameIdx, sigIdx, 15);
        outer.rememberDeclaredRange();
        jd.core.model.classfile.LocalVariable loopVar =
                new jd.core.model.classfile.LocalVariable(30, 10, nameIdx, sigIdx, 16);
        loopVar.rememberDeclaredRange();
        jd.core.model.classfile.LocalVariables lvs = new jd.core.model.classfile.LocalVariables();
        lvs.add(outer);
        lvs.add(loopVar);

        jd.core.model.instruction.fast.instruction.FastDeclaration outerDecl =
                new jd.core.model.instruction.fast.instruction.FastDeclaration(0, 1, outer, null);
        jd.core.model.instruction.fast.instruction.FastDeclaration loopDecl =
                new jd.core.model.instruction.fast.instruction.FastDeclaration(30, 2, loopVar, null);
        jd.core.model.instruction.fast.instruction.FastFor loop =
                new jd.core.model.instruction.fast.instruction.FastFor(
                        jd.core.model.instruction.fast.FastConstants.FOR, 30, 2, 40, loopDecl, null, null, java.util.List.of());

        java.lang.reflect.Method rename = jd.core.process.analyzer.instruction.fast.FastInstructionListBuilder.class
                .getDeclaredMethod("renameConflictingDeclarations",
                        jd.core.model.classfile.ConstantPool.class,
                        jd.core.model.classfile.LocalVariables.class,
                        java.util.List.class,
                        java.util.function.Supplier.class);
        rename.setAccessible(true);
        rename.invoke(null, cp, lvs, java.util.List.of(outerDecl, loop), (java.util.function.Supplier<java.util.Set<String>>) java.util.Set::of);

        assertEquals("i", outer.getName(cp));
        assertEquals("i2", loopVar.getName(cp));

        // Cover remaining branches: same slot, missing declaredEndPc, previous == current,
        // both same- and diff-signature conflicts, and FastFor without FastDeclaration init.
        jd.core.model.classfile.LocalVariable sameSlot =
                new jd.core.model.classfile.LocalVariable(40, 5, nameIdx, sigIdx, 15);
        sameSlot.rememberDeclaredRange();
        jd.core.model.classfile.LocalVariable synthetic =
                new jd.core.model.classfile.LocalVariable(45, 5, nameIdx, sigIdx, 17);
        jd.core.model.classfile.LocalVariable outerNoRange =
                new jd.core.model.classfile.LocalVariable(0, 5, nameIdx, sigIdx, 18);
        int strSigIdx = cp.addConstantUtf8("Ljava/lang/String;");
        jd.core.model.classfile.LocalVariable diffSig =
                new jd.core.model.classfile.LocalVariable(50, 5, nameIdx, strSigIdx, 19);
        jd.core.model.classfile.LocalVariable bothConflict =
                new jd.core.model.classfile.LocalVariable(55, 5, nameIdx, sigIdx, 20);
        bothConflict.rememberDeclaredRange();

        jd.core.model.classfile.LocalVariables lvs2 = new jd.core.model.classfile.LocalVariables();
        lvs2.add(outer);
        lvs2.add(sameSlot);
        lvs2.add(synthetic);
        lvs2.add(outerNoRange);
        lvs2.add(diffSig);
        lvs2.add(bothConflict);

        jd.core.model.instruction.fast.instruction.FastFor loopNoDecl =
                new jd.core.model.instruction.fast.instruction.FastFor(
                        jd.core.model.instruction.fast.FastConstants.FOR, 60, 3, 65, null, null, null, java.util.List.of());
        rename.invoke(null, cp, lvs2, java.util.List.of(
                new jd.core.model.instruction.fast.instruction.FastDeclaration(0, 1, outer, null),
                new jd.core.model.instruction.fast.instruction.FastDeclaration(0, 1, outer, null),
                new jd.core.model.instruction.fast.instruction.FastDeclaration(40, 2, sameSlot, null),
                new jd.core.model.instruction.fast.instruction.FastDeclaration(45, 2, synthetic, null),
                loopNoDecl), (java.util.function.Supplier<java.util.Set<String>>) java.util.Set::of);
        assertEquals("i", sameSlot.getName(cp));
        assertEquals("i", synthetic.getName(cp));

        rename.invoke(null, cp, lvs2, java.util.List.of(
                new jd.core.model.instruction.fast.instruction.FastDeclaration(0, 1, outerNoRange, null),
                new jd.core.model.instruction.fast.instruction.FastDeclaration(45, 2, synthetic, null)), (java.util.function.Supplier<java.util.Set<String>>) java.util.Set::of);
        assertEquals("i", synthetic.getName(cp));

        // Reset name for diffSig/bothConflict check
        jd.core.model.classfile.LocalVariable sameSigA =
                new jd.core.model.classfile.LocalVariable(0, 50, cp.addConstantUtf8("v"), sigIdx, 21);
        sameSigA.rememberDeclaredRange();
        jd.core.model.classfile.LocalVariable diffSigB =
                new jd.core.model.classfile.LocalVariable(10, 50, cp.addConstantUtf8("v"), strSigIdx, 22);
        jd.core.model.classfile.LocalVariable bothC =
                new jd.core.model.classfile.LocalVariable(20, 50, cp.addConstantUtf8("v"), sigIdx, 23);
        bothC.rememberDeclaredRange();
        jd.core.model.classfile.LocalVariables lvs3 = new jd.core.model.classfile.LocalVariables();
        lvs3.add(sameSigA);
        lvs3.add(diffSigB);
        lvs3.add(bothC);
        rename.invoke(null, cp, lvs3, java.util.List.of(
                new jd.core.model.instruction.fast.instruction.FastDeclaration(0, 1, sameSigA, null),
                new jd.core.model.instruction.fast.instruction.FastDeclaration(10, 2, diffSigB, null),
                new jd.core.model.instruction.fast.instruction.FastDeclaration(20, 3, bothC, null)), (java.util.function.Supplier<java.util.Set<String>>) java.util.Set::of);
        assertEquals("v2", diffSigB.getName(cp));
        assertEquals("v3", bothC.getName(cp));

        // Chained FastFor initializer where the second variable conflicts with outerK.
        jd.core.model.classfile.LocalVariable outerK =
                new jd.core.model.classfile.LocalVariable(0, 50, cp.addConstantUtf8("k"), sigIdx, 24);
        outerK.rememberDeclaredRange();
        jd.core.model.classfile.LocalVariable initA =
                new jd.core.model.classfile.LocalVariable(10, 20, cp.addConstantUtf8("a"), sigIdx, 25);
        initA.rememberDeclaredRange();
        jd.core.model.classfile.LocalVariable initK =
                new jd.core.model.classfile.LocalVariable(12, 18, cp.addConstantUtf8("k"), sigIdx, 26);
        initK.rememberDeclaredRange();
        jd.core.model.classfile.LocalVariables lvs4 = new jd.core.model.classfile.LocalVariables();
        lvs4.add(outerK);
        lvs4.add(initA);
        lvs4.add(initK);

        jd.core.model.instruction.bytecode.instruction.IStore storeA =
                new jd.core.model.instruction.bytecode.instruction.IStore(
                        org.apache.bcel.Const.ISTORE, 10, 1, 25,
                        new jd.core.model.instruction.bytecode.instruction.IConst(org.apache.bcel.Const.ICONST_0, 9, 1, 0));
        jd.core.model.instruction.bytecode.instruction.IStore storeK =
                new jd.core.model.instruction.bytecode.instruction.IStore(
                        org.apache.bcel.Const.ISTORE, 12, 1, 26,
                        new jd.core.model.instruction.bytecode.instruction.IConst(org.apache.bcel.Const.ICONST_1, 11, 1, 1));
        storeA.setNext(storeK);
        jd.core.model.instruction.fast.instruction.FastFor chainedLoop =
                new jd.core.model.instruction.fast.instruction.FastFor(
                        jd.core.model.instruction.fast.FastConstants.FOR, 10, 1, 30,
                        new jd.core.model.instruction.fast.instruction.FastDeclaration(10, 1, initA, storeA),
                        null, null, java.util.List.of());
        rename.invoke(null, cp, lvs4, java.util.List.of(
                new jd.core.model.instruction.fast.instruction.FastDeclaration(0, 1, outerK, null),
                chainedLoop), (java.util.function.Supplier<java.util.Set<String>>) java.util.Set::of);
        assertEquals("k", outerK.getName(cp));
        assertEquals("a", initA.getName(cp));
        assertEquals("k2", initK.getName(cp));

        // Reserved lambda parameter name k2 must be skipped when renaming a conflicting loop local.
        jd.core.model.classfile.LocalVariable outerR =
                new jd.core.model.classfile.LocalVariable(0, 50, cp.addConstantUtf8("r"), sigIdx, 27);
        outerR.rememberDeclaredRange();
        jd.core.model.classfile.LocalVariable loopR =
                new jd.core.model.classfile.LocalVariable(10, 20, cp.addConstantUtf8("r"), sigIdx, 28);
        loopR.rememberDeclaredRange();
        jd.core.model.classfile.LocalVariables lvs5 = new jd.core.model.classfile.LocalVariables();
        lvs5.add(outerR);
        lvs5.add(loopR);
        java.lang.reflect.Method renameWithReserved = jd.core.process.analyzer.instruction.fast.FastInstructionListBuilder.class
                .getDeclaredMethod("renameConflictingDeclarations",
                        jd.core.model.classfile.ConstantPool.class,
                        jd.core.model.classfile.LocalVariables.class,
                        java.util.List.class,
                        java.util.function.Supplier.class);
        renameWithReserved.setAccessible(true);
        renameWithReserved.invoke(null, cp, lvs5, java.util.List.of(
                new jd.core.model.instruction.fast.instruction.FastDeclaration(0, 1, outerR, null),
                new jd.core.model.instruction.fast.instruction.FastDeclaration(10, 1, loopR, null)),
                (java.util.function.Supplier<java.util.Set<String>>) () -> java.util.Set.of("r2"));
        assertEquals("r", outerR.getName(cp));
        assertEquals("r3", loopR.getName(cp));

        // Field capture name tracks the renamed outer LocalVariable dynamically.
        jd.core.model.classfile.Field capturedField = new jd.core.model.classfile.Field(
                new org.apache.bcel.classfile.Field(0, cp.addConstantUtf8("val$r"), sigIdx, null, null));
        int oldIdx = cp.addConstantUtf8("r");
        capturedField.setOuterMethodLocalVariableNameIndex(oldIdx);
        capturedField.setConstantPool(cp);
        assertEquals("r", capturedField.getOuterMethodLocalVariableName());
        capturedField.setOuterMethodLocalVariable(loopR, cp);
        assertEquals("r3", capturedField.getOuterMethodLocalVariableName());
    }

    /**
     * Source code cannot declare the overlap itself, so the loop local is given the name of the earlier local in the
     * compiled class, as ECJ does for two distinct slots.
     */
    @Test
    public void testLoopLocalNamedLikeAnEarlierLocalIsRenamed() throws Exception {
        Path classes = compile("SameName", """
                public class SameName {
                    public static int sum(int[] values, boolean flag) {
                        int total = 0;
                        if (flag) {
                            int i = values.length - 1;
                            do {
                                total += values[i];
                                i--;
                            } while (i >= 0);
                            for (int j = 0; j < values.length; j++) {
                                total += values[j];
                            }
                        }
                        return total;
                    }
                }
                """);
        Path classFile = classes.resolve("SameName.class");
        JavaClass javaClass = new ClassParser(classFile.toString()).parse();
        Constant[] constants = javaClass.getConstantPool().getConstantPool();
        for (int i = 0; i < constants.length; i++) {
            if (constants[i] instanceof ConstantUtf8 utf8 && "j".equals(utf8.getBytes())) {
                constants[i] = new ConstantUtf8("i");
            }
        }
        javaClass.dump(classFile.toFile());

        String out = decompile("SameName", zipLoader(classes));

        assertTrue(out, out.contains("for (int i2 = 0"));
        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve("SameName.java");
        Files.writeString(src, out, StandardCharsets.UTF_8);
        assertEquals(out, 0, ToolProvider.getSystemJavaCompiler()
                .run(null, null, null, "-proc:none", "-d", dir.toString(), src.toString()));
        try (URLClassLoader cl = new URLClassLoader(new URL[] { dir.toUri().toURL() })) {
            Method sum = cl.loadClass("SameName").getMethod("sum", int[].class, boolean.class);
            assertEquals(12, sum.invoke(null, new int[] { 1, 2, 3 }, true));
        }
    }

    /** A renamed local must not be hidden by, nor hide, any name declared around it or inside it. */
    @Test
    public void testNewNamesAvoidEveryNameDeclaredInTheSourceFile() throws Exception {
        Loader loader = compileToZipLoader("Names", """
                public class Names {
                    static int i3 = Integer.parseInt("3");

                    Runnable run(int i4) {
                        return () -> System.out.println(i3);
                    }

                    Object anonymous() {
                        return new Object() {
                            int field;

                            @Override
                            public int hashCode() {
                                int i2 = field + 7;
                                return i2;
                            }
                        };
                    }
                }
                """);
        jd.core.model.classfile.ClassFile cf = jd.core.process.deserializer.ClassFileDeserializer.deserialize(loader, "Names");
        jd.core.process.analyzer.classfile.ClassFileAnalyzer.analyze(new jd.core.model.reference.ReferenceMap(), cf);
        Method collect = jd.core.process.analyzer.instruction.fast.FastInstructionListBuilder.class
                .getDeclaredMethod("collectDeclaredNames", jd.core.model.classfile.ClassFile.class);
        collect.setAccessible(true);

        java.util.Set<?> names = (java.util.Set<?>) collect.invoke(null, cf);

        assertTrue(names.toString(), names.containsAll(java.util.Set.of("i2", "i3", "i4", "field")));
        // An anonymous class asks for the names of the whole source file
        assertEquals(names, collect.invoke(null, cf.getInnerClassFiles().get(0)));
    }

    private Loader compileToZipLoader(String className, String source) throws IOException {
        return zipLoader(compile(className, source));
    }

    private Path compile(String className, String source) throws IOException {
        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve(className + ".java");
        Files.writeString(src, source, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        int rc = compiler.run(null, null, null, "-proc:none", "-g", "-d", dir.toString(), src.toString());
        if (rc != 0) {
            throw new AssertionError("javac failed with exit code " + rc);
        }
        return dir;
    }

    private Loader zipLoader(Path dir) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos);
                Stream<Path> files = Files.walk(dir)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".class")).toList()) {
                String entry = dir.relativize(p).toString().replace('\\', '/');
                zos.putNextEntry(new ZipEntry(entry));
                Files.copy(p, zos);
                zos.closeEntry();
            }
        }
        return new ZipLoader(new ByteArrayInputStream(baos.toByteArray()));
    }
}
