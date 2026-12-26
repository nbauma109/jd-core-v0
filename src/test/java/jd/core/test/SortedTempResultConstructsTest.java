package jd.core.test;

import static org.junit.Assert.assertEquals;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

import org.apache.bcel.Const;
import org.apache.bcel.classfile.ClassParser;
import org.apache.bcel.classfile.JavaClass;
import org.apache.bcel.generic.GotoInstruction;
import org.apache.bcel.generic.InstructionHandle;
import org.apache.bcel.generic.InstructionList;
import org.jd.core.v1.api.loader.Loader;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Regression test for issue #554: a jump out of a block which an if skips, a variable receiving classes with a common
 * interface, and a diamond receiving a call whose parameter has a lower bound.
 */
public class SortedTempResultConstructsTest extends AbstractTestCase {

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
    public void testLabeledBlockInsideIfElse() throws Exception {
        String source = """
                public class SameOrder {
                    public static String run(int[] columns) {
                        int[] indexes;
                        if (columns != null) {
                            indexes = columns.clone();
                            sameOrder: {
                                for (int i = 0; i < indexes.length; i++) {
                                    if (indexes[i] != i) {
                                        break sameOrder;
                                    }
                                }
                                indexes = null;
                            }
                        } else {
                            indexes = null;
                        }
                        return java.util.Arrays.toString(indexes);
                    }
                }
                """;

        Path original = compile("SameOrder", source);
        jumpThroughTheGotoWhichSkipsTheElse(original.resolve("SameOrder.class"));
        assertSameResult(original, "SameOrder", new Class<?>[] { int[].class }, new int[] { 1, 0 });
    }

    /** As in h2: the break jumps to the goto which skips the else block, instead of to the target of this goto */
    private static void jumpThroughTheGotoWhichSkipsTheElse(Path file) throws IOException {
        JavaClass javaClass = new ClassParser(file.toString()).parse();
        // No stack map frames to update before Java 6
        javaClass.setMajor(Const.MAJOR_1_5);
        for (org.apache.bcel.classfile.Method method : javaClass.getMethods()) {
            if ("run".equals(method.getName())) {
                InstructionList list = new InstructionList(method.getCode().getCode());
                List<GotoInstruction> forward = Arrays.stream(list.getInstructionHandles())
                        .filter(handle -> handle.getInstruction() instanceof GotoInstruction jump
                                && jump.getTarget().getPosition() > handle.getPosition())
                        .map(handle -> (GotoInstruction) handle.getInstruction())
                        .toList();
                // The break of the loop, then the goto which skips the else block
                InstructionHandle skip = Arrays.stream(list.getInstructionHandles())
                        .filter(handle -> handle.getInstruction() == forward.get(forward.size() - 1))
                        .findFirst().orElseThrow();
                assertEquals(2, forward.size());
                forward.get(0).setTarget(skip);
                method.getCode().setCode(list.getByteCode());
            }
        }
        javaClass.dump(file.toFile());
    }

    @Test
    public void testCommonInterfaceAndRawReceiver() throws Exception {
        String source = """
                public class Merged {
                    interface Kind<T> {
                        String name();
                    }
                    static class Base<T> implements Kind<T> {
                        public String name() {
                            return "base";
                        }
                    }
                    static class Text extends Base<String> {
                    }
                    static class Missing implements Kind<String> {
                        public String name() {
                            return "missing";
                        }
                    }
                    static class Builder<K> {
                        private Kind<? super K> kind;
                        Builder<K> keyType(Kind<? super K> type) {
                            kind = type;
                            return this;
                        }
                    }
                    public static String run(boolean present) {
                        Text text = new Text();
                        Kind<String> kind;
                        if (present) {
                            kind = text;
                        } else {
                            kind = new Missing();
                        }
                        Builder<String> builder = new Builder<String>().keyType(text);
                        return kind.name() + builder.kind.name();
                    }
                }
                """;

        assertSameResult(compile("Merged", source), "Merged", new Class<?>[] { boolean.class }, false);
    }

    @Test
    public void testSupertypesAndDiamondsWhichStay() throws Exception {
        String source = """
                import java.util.ArrayList;
                import java.util.List;

                public class Kept {
                    interface Named {
                        String name();
                    }
                    interface Sized {
                        int size();
                    }
                    static class Parent {
                        public String parent() {
                            return "parent";
                        }
                    }
                    static class Child extends Parent {
                    }
                    static class Other extends Parent implements Sized, Named {
                        public int size() {
                            return 1;
                        }
                        public String name() {
                            return "other";
                        }
                    }
                    static class Alone implements Named {
                        public String name() {
                            return "alone";
                        }
                    }
                    static class Box<T> {
                        private T value;
                        Box() {
                        }
                        Box(T value) {
                            this.value = value;
                        }
                        String describe() {
                            return "box" + value;
                        }
                        String put(T item) {
                            return "put" + item;
                        }
                        String bounded(List<? super String> target) {
                            return "bounded" + target.size();
                        }
                        String both(List<? super String> target, T item) {
                            return target.size() + "" + item;
                        }
                    }
                    public static String run(boolean flag) {
                        StringBuilder result = new StringBuilder();
                        Parent parent = new Parent();
                        if (flag) {
                            parent = new Child();
                        }
                        result.append(parent.parent());
                        Named named = new Other();
                        if (flag) {
                            named = new Alone();
                        }
                        result.append(named.name());
                        result.append(new Box<String>("a").describe());
                        result.append(new Box<>().describe());
                        result.append(new Box<String>().put("b"));
                        result.append(new Box<Integer>().bounded(new ArrayList<String>()));
                        result.append(new Box<String>().both(new ArrayList<String>(), "c"));
                        return result.toString();
                    }
                }
                """;

        assertSameResult(compile("Kept", source), "Kept", new Class<?>[] { boolean.class }, true);
    }

    @Test
    public void testDiamondKeptForMethodTypeVariable() throws Exception {
        String source = """
                import java.util.ArrayList;
                import java.util.List;

                public class Thrown {
                    static class Box<T> {
                        <E extends Exception> void run(List<? super E> target) throws E {
                        }
                    }
                    public static int run(boolean flag) {
                        List<RuntimeException> target = new ArrayList<>();
                        new Box<>().run(target);
                        return target.size();
                    }
                }
                """;

        assertSameResult(compile("Thrown", source), "Thrown", new Class<?>[] { boolean.class }, true);
    }

    @Test
    public void testDiamondDroppedForMethodVariableBoundedByClassVariable() throws Exception {
        String source = """
                import java.util.ArrayList;
                import java.util.List;

                public class Bounded {
                    static class Box<T> {
                        <E extends List<T>> int run(List<? super E> target) {
                            return target.size();
                        }
                    }
                    public static int run(boolean flag) {
                        List<List<String>> target = new ArrayList<>();
                        return new Box<String>().run(target);
                    }
                }
                """;

        assertSameResult(compile("Bounded", source), "Bounded", new Class<?>[] { boolean.class }, true);
    }

    @Test
    public void testCommonInterfaceInheritedAlongSeveralPaths() throws Exception {
        String source = """
                public class Paths {
                    interface Top {
                        String name();
                    }
                    interface Left0 extends Top {
                    }
                    interface Right0 extends Top {
                    }
                    interface Left1 extends Left0, Right0 {
                    }
                    interface Right1 extends Left0, Right0 {
                    }
                    interface Left2 extends Left1, Right1 {
                    }
                    interface Right2 extends Left1, Right1 {
                    }
                    interface Left3 extends Left2, Right2 {
                    }
                    interface Right3 extends Left2, Right2 {
                    }
                    interface Left4 extends Left3, Right3 {
                    }
                    interface Right4 extends Left3, Right3 {
                    }
                    static class Deep implements Left4, Right4 {
                        public String name() {
                            return "deep";
                        }
                    }
                    static class Flat implements Top {
                        public String name() {
                            return "flat";
                        }
                    }
                    public static String run(boolean flag) {
                        Top top = new Deep();
                        if (flag) {
                            top = new Flat();
                        }
                        return top.name();
                    }
                }
                """;

        assertSameResult(compile("Paths", source), "Paths", new Class<?>[] { boolean.class }, true);
    }

    private void assertSameResult(Path original, String name, Class<?>[] types, Object... args) throws Exception {
        String out = decompile(name, load(original));
        Path recompiled = compile(name, out);
        assertEquals("Behaviour changed:\n" + out, invoke(original, name, types, args),
                invoke(recompiled, name, types, args));
    }

    private Path compile(String name, String source) throws IOException {
        Path dir = tmp.newFolder().toPath();
        Path file = dir.resolve(name + ".java");
        Files.writeString(file, source, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertEquals("Compilation failed:\n" + source, 0,
                compiler.run(null, null, null, "-g:none", "-proc:none", "-d", dir.toString(), file.toString()));
        return dir;
    }

    private static Loader load(Path dir) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes);
                Stream<Path> files = Files.list(dir)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".class")).toList()) {
                zip.putNextEntry(new ZipEntry(file.getFileName().toString()));
                zip.write(Files.readAllBytes(file));
            }
        }
        return new ZipLoader(new ByteArrayInputStream(bytes.toByteArray()));
    }

    private static Object invoke(Path dir, String name, Class<?>[] types, Object[] args) throws Exception {
        try (URLClassLoader loader = new URLClassLoader(new URL[] { dir.toUri().toURL() }, null)) {
            return loader.loadClass(name).getMethod("run", types).invoke(null, args);
        }
    }
}
