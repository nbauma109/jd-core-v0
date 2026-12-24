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
                        java.util.List.class);
        rename.setAccessible(true);
        rename.invoke(null, cp, lvs, java.util.List.of(outerDecl, loop));

        assertEquals("i", outer.getName(cp));
        assertEquals("i2", loopVar.getName(cp));
    }

    private Loader compileToZipLoader(String className, String source) throws IOException {
        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve(className + ".java");
        Files.writeString(src, source, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        int rc = compiler.run(null, null, null, "-proc:none", "-g", "-d", dir.toString(), src.toString());
        if (rc != 0) {
            throw new AssertionError("javac failed with exit code " + rc);
        }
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
