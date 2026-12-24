package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
import java.util.List;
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
 * Regression test for issue #550: reusing a synthetic {@code synchronized}
 * monitor slot for an enhanced-for {@code Iterator} after exiting the monitor
 * must not emit undeclared {@code ???} placeholders.
 */
public class SynchronizedMonitorReuseTest extends AbstractTestCase {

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
    public void testIteratorAfterSynchronizedSnapshot() throws Exception {
        String source = """
                import java.util.ArrayList;
                import java.util.HashSet;
                import java.util.List;
                import java.util.Set;

                public class DbLike {
                    private final Set<String> commitListeners = new HashSet<>();

                    public void add(String name) {
                        commitListeners.add(name);
                    }

                    public List<String> onCommit(boolean commit) {
                        Set<String> listeners;
                        synchronized (this) {
                            listeners = new HashSet<>(this.commitListeners);
                        }
                        List<String> out = new ArrayList<>();
                        for (String listener : listeners) {
                            out.add(commit ? "commit:" + listener : "rollback:" + listener);
                        }
                        return out;
                    }
                }
                """;

        Loader loader = compileToZipLoader("DbLike", source);
        String out = decompile("DbLike", loader);
        assertFalse(out, out.contains("???"));
        assertTrue(out, out.contains("for (String listener : listeners)"));

        // Recompile and verify runtime behavior.
        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve("DbLike.java");
        Files.writeString(src, out, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertEquals(0, compiler.run(null, null, null, "-proc:none", "-d", dir.toString(), src.toString()));

        try (URLClassLoader cl = new URLClassLoader(new URL[] { dir.toUri().toURL() })) {
            Class<?> cls = cl.loadClass("DbLike");
            Object instance = cls.getDeclaredConstructor().newInstance();
            Method add = cls.getMethod("add", String.class);
            add.invoke(instance, "a");
            Method onCommit = cls.getMethod("onCommit", boolean.class);
            @SuppressWarnings("unchecked")
            List<String> committed = (List<String>) onCommit.invoke(instance, true);
            assertEquals(List.of("commit:a"), committed);
            @SuppressWarnings("unchecked")
            List<String> rolledBack = (List<String>) onCommit.invoke(instance, false);
            assertEquals(List.of("rollback:a"), rolledBack);
        }
    }

    @Test
    public void testIsMonitorVariableHelper() throws Exception {
        Loader loader = compileToZipLoader("MonitorHelperHost", "public class MonitorHelperHost {}");
        jd.core.model.classfile.ClassFile cf =
                jd.core.process.deserializer.ClassFileDeserializer.deserialize(loader, "MonitorHelperHost");
        jd.core.model.classfile.ConstantPool cp = cf.getConstantPool();
        int objSig = cp.addConstantUtf8("Ljava/lang/Object;");
        int otherName = cp.addConstantUtf8("obj");
        int strSig = cp.addConstantUtf8("Ljava/lang/String;");

        java.lang.reflect.Method isMonitor =
                jd.core.process.analyzer.classfile.LocalVariableAnalyzer.class
                        .getDeclaredMethod("isMonitorVariable",
                                jd.core.model.classfile.ConstantPool.class,
                                jd.core.model.classfile.LocalVariable.class);
        isMonitor.setAccessible(true);

        var monitorLv = new jd.core.model.classfile.LocalVariable(0, 10, objSig, objSig, 3);
        var namedObjLv = new jd.core.model.classfile.LocalVariable(0, 10, otherName, objSig, 3);
        var unnamedLv = new jd.core.model.classfile.LocalVariable(0, 10, -1, objSig, 3);
        var strSameIdxLv = new jd.core.model.classfile.LocalVariable(0, 10, strSig, strSig, 3);

        assertTrue((boolean) isMonitor.invoke(null, cp, monitorLv));
        assertFalse((boolean) isMonitor.invoke(null, cp, namedObjLv));
        assertFalse((boolean) isMonitor.invoke(null, cp, unnamedLv));
        assertFalse((boolean) isMonitor.invoke(null, cp, strSameIdxLv));

        // Reusing a synthetic monitor slot with an IStore must also start a fresh local variable.
        java.lang.reflect.Method updateRange =
                jd.core.process.analyzer.classfile.LocalVariableAnalyzer.class
                        .getDeclaredMethod("updateRangeOfPreviousVariable",
                                jd.core.model.classfile.ClassFile.class,
                                jd.core.model.classfile.LocalVariables.class,
                                jd.core.model.instruction.bytecode.instruction.IndexInstruction.class);
        updateRange.setAccessible(true);
        var lvs = new jd.core.model.classfile.LocalVariables();
        lvs.add(monitorLv);
        var istore = new jd.core.model.instruction.bytecode.instruction.IStore(
                org.apache.bcel.Const.ISTORE, 30, 1, 3,
                new jd.core.model.instruction.bytecode.instruction.IConst(org.apache.bcel.Const.ICONST_0, 29, 1, 0));
        updateRange.invoke(null, cf, lvs, istore);
        assertEquals(2, lvs.size());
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
