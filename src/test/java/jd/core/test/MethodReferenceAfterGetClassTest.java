package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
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
 * Regression test for issue #547: an {@code instance.getClass()} argument
 * immediately followed by an {@code invokedynamic} method reference must not
 * be stripped as a synthetic {@code getClass(); pop} null check.
 */
public class MethodReferenceAfterGetClassTest extends AbstractTestCase {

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
    public void testMethodReferenceAfterGetClassArgument() throws Exception {
        String source = """
                import java.lang.reflect.Field;
                import java.lang.reflect.Modifier;
                import java.util.function.Predicate;

                public class TempDirLike {
                    public void injectInstanceFields(Object context, Object instance) {
                        injectFields(context, instance, instance.getClass(), TempDirLike::isNotStatic);
                    }

                    public void injectStaticFields(Object context, Class<?> testClass) {
                        injectFields(context, null, testClass, TempDirLike::isStatic);
                    }

                    private void injectFields(Object context, Object instance, Class<?> type, Predicate<Field> predicate) {
                    }

                    private static boolean isStatic(Field field) {
                        return Modifier.isStatic(field.getModifiers());
                    }

                    private static boolean isNotStatic(Field field) {
                        return !isStatic(field);
                    }

                    public String boundMethodRefAfterRealStatement(String s) {
                        System.out.println(s);
                        return apply(s::toUpperCase);
                    }

                    private String apply(java.util.function.Supplier<String> supplier) {
                        return supplier.get();
                    }
                }
                """;

        Loader loader = compileToZipLoader("TempDirLike", source);
        String out = decompile("TempDirLike", loader);
        assertFalse(out, out.contains("/* Error */"));
        assertTrue(out, out.contains("injectFields(context, instance, instance.getClass(), TempDirLike::isNotStatic);"));
        assertTrue(out, out.contains("injectFields(context, null, testClass, TempDirLike::isStatic);"));
        assertTrue(out, out.contains("System.out.println(s);"));
    }

    @Test
    public void testDiscardedGetClassPopBeforeInvokeDynamicIsRemoved() throws Exception {
        String source = """
                import java.util.function.Supplier;
                public class DiscardedGetClassHost {
                    public String call(String s) {
                        s.getClass();
                        Supplier<String> sup = s::toUpperCase;
                        return sup.get();
                    }
                }
                """;
        Loader loader = compileToZipLoader("DiscardedGetClassHost", source);
        jd.core.model.classfile.ClassFile cf =
                jd.core.process.deserializer.ClassFileDeserializer.deserialize(loader, "DiscardedGetClassHost");
        jd.core.model.classfile.ConstantPool cp = cf.getConstantPool();
        int getClassIdx = -1;
        int indyIdx = -1;
        for (int i = 1; i < cp.size(); i++) {
            var c = cp.get(i);
            if (c instanceof org.apache.bcel.classfile.ConstantMethodref cmr) {
                var nat = cp.getConstantNameAndType(cmr.getNameAndTypeIndex());
                if ("getClass".equals(cp.getConstantUtf8(nat.getNameIndex()))
                        && "()Ljava/lang/Class;".equals(cp.getConstantUtf8(nat.getSignatureIndex()))) {
                    getClassIdx = i;
                }
            } else if (c instanceof org.apache.bcel.classfile.ConstantInvokeDynamic) {
                indyIdx = i;
            }
        }
        assertTrue(getClassIdx > 0 && indyIdx > 0);
        jd.core.model.classfile.Method m = cf.getMethods()[1];
        jd.core.model.instruction.bytecode.instruction.Invokevirtual getClassCall =
                new jd.core.model.instruction.bytecode.instruction.Invokevirtual(
                        org.apache.bcel.Const.INVOKEVIRTUAL, 0, 1, getClassIdx,
                        new jd.core.model.instruction.bytecode.instruction.ALoad(org.apache.bcel.Const.ALOAD, 0, 1, 1),
                        java.util.List.of());
        jd.core.model.instruction.bytecode.instruction.Pop pop =
                new jd.core.model.instruction.bytecode.instruction.Pop(org.apache.bcel.Const.POP, 3, 1, getClassCall);
        java.util.List<jd.core.model.instruction.bytecode.instruction.Instruction> list = new java.util.ArrayList<>();
        list.add(pop);
        java.util.List<jd.core.model.instruction.bytecode.instruction.Instruction> listForAnalyze = new java.util.ArrayList<>();
        listForAnalyze.add(getClassCall);
        java.util.Deque<jd.core.model.instruction.bytecode.instruction.Instruction> stack = new java.util.ArrayDeque<>();
        stack.push(new jd.core.model.instruction.bytecode.instruction.ALoad(org.apache.bcel.Const.ALOAD, 0, 1, 1));
        byte[] code = {
                (byte) org.apache.bcel.Const.INVOKEDYNAMIC,
                (byte) ((indyIdx >> 8) & 0xFF),
                (byte) (indyIdx & 0xFF),
                0, 0
        };
        new jd.core.process.analyzer.instruction.bytecode.factory.InvokeDynamicFactory()
                .create(cf, m, list, listForAnalyze, stack, code, 0, 1, new boolean[code.length]);
        assertTrue(list.isEmpty());
        assertTrue(listForAnalyze.isEmpty());

        // Pop of a different instruction must NOT strip getClass().
        var otherCall = new jd.core.model.instruction.bytecode.instruction.ALoad(org.apache.bcel.Const.ALOAD, 0, 1, 2);
        var unrelatedPop = new jd.core.model.instruction.bytecode.instruction.Pop(org.apache.bcel.Const.POP, 3, 1, otherCall);
        list.add(unrelatedPop);
        listForAnalyze.add(getClassCall);
        stack.push(new jd.core.model.instruction.bytecode.instruction.ALoad(org.apache.bcel.Const.ALOAD, 0, 1, 1));
        new jd.core.process.analyzer.instruction.bytecode.factory.InvokeDynamicFactory()
                .create(cf, m, list, listForAnalyze, stack, code, 0, 1, new boolean[code.length]);
        assertEquals(1, list.size());
        assertEquals(1, listForAnalyze.size());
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
