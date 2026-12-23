package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

import org.apache.bcel.Const;
import org.jd.core.v1.model.javasyntax.type.BaseTypeArgument;
import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.model.javasyntax.type.WildcardSuperTypeArgument;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import jd.core.model.classfile.ClassFile;
import jd.core.model.classfile.ConstantPool;
import jd.core.model.classfile.LocalVariable;
import jd.core.model.classfile.LocalVariables;
import jd.core.model.instruction.bytecode.ByteCodeConstants;
import jd.core.model.instruction.bytecode.instruction.ALoad;
import jd.core.model.instruction.bytecode.instruction.ANewArray;
import jd.core.model.instruction.bytecode.instruction.ArrayLength;
import jd.core.model.instruction.bytecode.instruction.ArrayStoreInstruction;
import jd.core.model.instruction.bytecode.instruction.CheckCast;
import jd.core.model.instruction.bytecode.instruction.DupLoad;
import jd.core.model.instruction.bytecode.instruction.DupStore;
import jd.core.model.instruction.bytecode.instruction.IConst;
import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.bytecode.instruction.Invokestatic;
import jd.core.model.instruction.bytecode.instruction.ReturnInstruction;
import jd.core.model.instruction.bytecode.instruction.TernaryOperator;
import jd.core.model.reference.ReferenceMap;
import jd.core.process.analyzer.classfile.visitor.ReplaceRedundantCastVisitor;
import jd.core.process.analyzer.instruction.fast.FastInstructionListBuilder;
import jd.core.process.analyzer.instruction.fast.reconstructor.InitArrayInstructionReconstructor;
import jd.core.process.deserializer.ClassFileDeserializer;
import jd.core.process.writer.visitor.SourceWriterVisitor;

/**
 * Targeted bytecode edge cases covering branches added for Commons Lang 3.22.0 in
 * {@code ClassFileAnalyzer}, {@code InitArrayInstructionReconstructor}, {@code FastInstructionListBuilder},
 * {@code ReplaceRedundantCastVisitor}, and {@code SourceWriterVisitor}.
 */
public class DecompilerCoverageEdgeCasesTest extends AbstractTestCase {

    @Rule
    public TemporaryFolder temporary = new TemporaryFolder();

    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Override
    protected boolean recompile() {
        return false;
    }

    @Test
    public void testNonSyntheticNullSuperConstructors() throws Exception {
        String source = """
                package ctors;

                public class NonSyntheticCtors {
                    static class Base1 {
                        Base1(String s) {}
                    }
                    static class Sub1 extends Base1 {
                        Sub1() {
                            super(null);
                        }
                    }

                    static class Base2 {
                        Base2(int a, String s) {}
                    }
                    static class Sub2 extends Base2 {
                        Sub2() {
                            super(1, null);
                        }
                    }

                    class OuterBase {
                        OuterBase(String s) {}
                    }
                    class OuterSub extends OuterBase {
                        OuterSub() {
                            super(null);
                        }
                    }
                }
                """;
        byte[] jar = compileToJar("ctors/NonSyntheticCtors.java", source, "8", "-g", "ctors");
        String output = decompile("ctors/NonSyntheticCtors", new ZipLoader(new ByteArrayInputStream(jar)), "8");
        assertTrue(output, output.contains("super(null)"));
        assertTrue(output, output.contains("super(1, null)"));
    }

    @Test
    public void testBranchCoverageEdgeCases() throws Exception {
        String source = """
                package cov;

                import java.util.List;
                import java.util.Objects;
                import java.util.function.Consumer;
                import java.util.function.Predicate;
                import java.util.stream.Stream;

                public class CovEdges {
                    interface TwoMethods {
                        void a();
                        void b();
                    }

                    interface PlainFn {
                        void run(String s);
                    }

                    interface PlainFn2 {
                        void run(Integer i);
                    }

                    static class Builder<T> {
                        static <T> Builder<T> create() {
                            return new Builder<>();
                        }
                        static Builder<String> plainCreate() {
                            return new Builder<>();
                        }
                        static <T> Builder<T> ofArg(T ignored) {
                            return new Builder<>();
                        }
                        Builder<T> step() {
                            return this;
                        }
                    }

                    static class GenericBox<T> {
                        T value;
                        T get() { return value; }
                    }

                    static final Builder<String> FIELD_BUILDER = Builder.plainCreate().step();
                    static final int CONST_FIRST = computeFirst();
                    static final int CONST_SECOND = CONST_FIRST + 1;

                    static int computeFirst() {
                        return 42;
                    }

                    static void takeBuilder(Builder<String> b) {}
                    static void takeNested(Builder<List<String>> b) {}
                    static void takeWild(Builder<?> b) {}
                    @SuppressWarnings("rawtypes")
                    static void takeRaw(Builder b) {}

                    static void builders() {
                        takeBuilder(Builder.plainCreate().step());
                        takeNested(Builder.<List<String>>create().step());
                        takeWild(Builder.create().step());
                        takeRaw(Builder.create().step());
                        takeBuilder(Builder.ofArg("x").step());
                        Builder<String> local = Builder.<String>create().step();
                        Objects.requireNonNull(local);
                    }

                    // InitArrayInstructionReconstructor branches
                    static String[] ternaryTrue(boolean flag, String[] other) {
                        return flag ? new String[] { "a" } : other;
                    }

                    static String[] ternaryEmpty(boolean flag, String[] other) {
                        return flag ? other : new String[1];
                    }

                    static String[] ternaryTwo(boolean flag, String[] other) {
                        return flag ? other : new String[] { "a", "b" };
                    }

                    static String[] ternaryIndexOne(boolean flag, String[] other) {
                        String[] arr = new String[2];
                        arr[1] = flag ? "x" : "y";
                        return arr;
                    }

                    static String[] endArray() {
                        return new String[1];
                    }

                    static String[] ternarySingle(boolean flag, String[] other) {
                        return flag ? other : new String[] { "only" };
                    }

                    // ReplaceRedundantCastVisitor branches
                    static <T> T pickSecond(int index, T value) {
                        return value;
                    }

                    static Object rawReturn() {
                        return "hello";
                    }

                    static int castCalls(String s, List<String> list, @SuppressWarnings("rawtypes") Class rawClass, Class<?> wildClass) {
                        int a = ((String) rawReturn()).length();
                        int b = ((String) pickSecond(0, s)).length();
                        int c = Objects.requireNonNull(s).length();
                        int d = rawClass.getEnumConstants() == null ? 0 : rawClass.getEnumConstants().length;
                        int e = wildClass.getEnumConstants() == null ? 0 : wildClass.getEnumConstants().length;
                        int f = list.size();
                        return a + b + c + d + e + f;
                    }

                    // Array overload disambiguation
                    static void arrCall(Object x) {}
                    static void arrCall(CharSequence[] x) {}
                    static void arrCall(Number[] x) {}

                    static void callArrays(String[] strings, Object[] objs, Integer[] ints, int[] prims) {
                        arrCall(strings);
                        arrCall(objs);
                        arrCall(ints);
                        arrCall(prims);
                    }

                    // Widening casts and non-matching binary ops
                    static double ops(int a, int b, float f, long l, double d) {
                        double r1 = (double) a / b;
                        float r2 = (float) a / b;
                        long r3 = (long) a * b;
                        double r4 = a + d;
                        int r5 = a + b;
                        float r6 = f - a;
                        long r7 = l % a;
                        return r1 + r2 + r3 + r4 + r5 + r6 + r7;
                    }

                    // Wildcard streams / local store casts
                    static Stream<?> wrap(Stream<?> s) {
                        return s;
                    }

                    @SuppressWarnings("unchecked")
                    static <E> Stream<E> castWild(Class<E> cls, Stream<?> s) {
                        Stream<E> out = (Stream<E>) wrap(s).filter(cls::isInstance);
                        return out;
                    }

                    @SuppressWarnings("unchecked")
                    static <E> Stream<E> castConcrete(Stream<E> s) {
                        Stream<E> out = s.filter(Objects::nonNull);
                        return out;
                    }

                    // Functional interface overload disambiguation
                    static void ov(Consumer<? super String> c) {}
                    static void ov(Predicate<? super String> p) {}
                    static void ovPlain(PlainFn a) {}
                    static void ovPlain(PlainFn2 b) {}
                    static void ovTwo(TwoMethods t) {}
                    static void ovTwo(Runnable r) {}
                    static void ovMix(PlainFn a) {}
                    static void ovMix(Consumer<String> b) {}
                    static <E> void ovSuper(Consumer<? super E> c) {}
                    static <E> void ovSuper(Predicate<? super E> p) {}

                    static void invokeOverloads() {
                        ov((Consumer<String>) s -> {});
                        ov((Predicate<String>) s -> true);
                        ovPlain((PlainFn) s -> {});
                        ovPlain((PlainFn2) i -> {});
                        ovTwo(() -> {});
                        ovMix((PlainFn) s -> {});
                        ovMix((Consumer<String>) s -> {});
                        ovSuper(e -> {});
                        ovSuper(e -> true);
                    }

                    // Switch declarations and loop breaks
                    static int switchNested(int kind, boolean flag) {
                        int result;
                        switch (kind) {
                            case 1:
                                result = 10;
                                break;
                            case 2:
                                if (flag) {
                                    result = 20;
                                } else {
                                    result = 25;
                                }
                                break;
                            default:
                                result = 30;
                                break;
                        }
                        return result;
                    }

                    static int whileAndBreak(int[] arr) {
                        int i = 0;
                        int total = 0;
                        while (i < arr.length) {
                            if (arr[i] < 0) {
                                i++;
                                continue;
                            }
                            if (arr[i] == 0) {
                                break;
                            }
                            total += arr[i];
                            i++;
                        }
                        return total;
                    }

                    static int infiniteLoop(int n) {
                        int i = 0;
                        for (;;) {
                            if (i < n) {
                                i++;
                            } else {
                                break;
                            }
                        }
                        return i;
                    }
                }
                """;
        byte[] jar = compileToJar("cov/CovEdges.java", source, "17", "-g", "cov-dbg");
        String output = decompile("cov/CovEdges", new ZipLoader(new ByteArrayInputStream(jar)));
        assertTrue(output, output.contains("Builder"));
        assertTrue(output, output.contains("ternarySingle"));
        assertTrue(output, output.contains("whileAndBreak"));
        assertTrue(output, output.contains("infiniteLoop"));
    }

    @Test
    public void testInitArrayReconstructorTernaryBranches() {
        // 1. firstDupStoreIndex + 1 == length
        DupStore dup1 = new DupStore(ByteCodeConstants.DUPSTORE, 0, 1,
                new ANewArray(Const.ANEWARRAY, 0, 1, 1, new IConst(ByteCodeConstants.ICONST, 0, 1, 1)));
        List<Instruction> list1 = new ArrayList<>(List.of(dup1));
        InitArrayInstructionReconstructor.reconstruct(list1);
        assertEquals(1, list1.size());

        // 2. next instruction is not a TernaryOperator
        DupStore dup2 = new DupStore(ByteCodeConstants.DUPSTORE, 0, 1,
                new ANewArray(Const.ANEWARRAY, 0, 1, 1, new IConst(ByteCodeConstants.ICONST, 0, 1, 1)));
        List<Instruction> list2 = new ArrayList<>(List.of(dup2,
                new ReturnInstruction(Const.ARETURN, 1, 1, dup2.getDupLoad1(), "Ljava/lang/Object;")));
        InitArrayInstructionReconstructor.reconstruct(list2);
        assertEquals(2, list2.size());

        // 3. TernaryOperator whose value2 is not an ArrayStoreInstruction
        DupStore dup3 = new DupStore(ByteCodeConstants.DUPSTORE, 0, 1,
                new ANewArray(Const.ANEWARRAY, 0, 1, 1, new IConst(ByteCodeConstants.ICONST, 0, 1, 1)));
        TernaryOperator t3 = new TernaryOperator(ByteCodeConstants.TERNARYOP, 1, 1,
                new IConst(ByteCodeConstants.ICONST, 1, 1, 1),
                new IConst(ByteCodeConstants.ICONST, 1, 1, 0),
                new IConst(ByteCodeConstants.ICONST, 1, 1, 0));
        List<Instruction> list3 = new ArrayList<>(List.of(dup3, t3));
        InitArrayInstructionReconstructor.reconstruct(list3);
        assertEquals(2, list3.size());

        // 4. ArrayStoreInstruction whose arrayref is not a DupLoad
        DupStore dup4 = new DupStore(ByteCodeConstants.DUPSTORE, 0, 1,
                new ANewArray(Const.ANEWARRAY, 0, 1, 1, new IConst(ByteCodeConstants.ICONST, 0, 1, 1)));
        ArrayStoreInstruction s4 = new ArrayStoreInstruction(Const.AASTORE, 2, 1,
                new IConst(ByteCodeConstants.ICONST, 2, 1, 0),
                new IConst(ByteCodeConstants.ICONST, 2, 1, 0),
                "Ljava/lang/Object;",
                new IConst(ByteCodeConstants.ICONST, 2, 1, 0));
        TernaryOperator t4 = new TernaryOperator(ByteCodeConstants.TERNARYOP, 1, 1,
                new IConst(ByteCodeConstants.ICONST, 1, 1, 1),
                new IConst(ByteCodeConstants.ICONST, 1, 1, 0),
                s4);
        List<Instruction> list4 = new ArrayList<>(List.of(dup4, t4));
        InitArrayInstructionReconstructor.reconstruct(list4);
        assertEquals(2, list4.size());

        // 5. ArrayStoreInstruction whose DupLoad belongs to a different DupStore
        DupStore other = new DupStore(ByteCodeConstants.DUPSTORE, 99, 1,
                new ANewArray(Const.ANEWARRAY, 99, 1, 1, new IConst(ByteCodeConstants.ICONST, 99, 1, 1)));
        DupStore dup5 = new DupStore(ByteCodeConstants.DUPSTORE, 0, 1,
                new ANewArray(Const.ANEWARRAY, 0, 1, 1, new IConst(ByteCodeConstants.ICONST, 0, 1, 1)));
        ArrayStoreInstruction s5 = new ArrayStoreInstruction(Const.AASTORE, 2, 1,
                new DupLoad(ByteCodeConstants.DUPLOAD, 99, 1, other),
                new IConst(ByteCodeConstants.ICONST, 2, 1, 0),
                "Ljava/lang/Object;",
                new IConst(ByteCodeConstants.ICONST, 2, 1, 0));
        TernaryOperator t5 = new TernaryOperator(ByteCodeConstants.TERNARYOP, 1, 1,
                new IConst(ByteCodeConstants.ICONST, 1, 1, 1),
                new IConst(ByteCodeConstants.ICONST, 1, 1, 0),
                s5);
        List<Instruction> list5 = new ArrayList<>(List.of(dup5, t5));
        InitArrayInstructionReconstructor.reconstruct(list5);
        assertEquals(2, list5.size());

        // 6. ArrayStoreInstruction with index != 0
        DupStore dup6 = new DupStore(ByteCodeConstants.DUPSTORE, 0, 1,
                new ANewArray(Const.ANEWARRAY, 0, 1, 1, new IConst(ByteCodeConstants.ICONST, 0, 1, 1)));
        ArrayStoreInstruction s6 = new ArrayStoreInstruction(Const.AASTORE, 2, 1,
                new DupLoad(ByteCodeConstants.DUPLOAD, 0, 1, dup6),
                new IConst(ByteCodeConstants.ICONST, 2, 1, 1),
                "Ljava/lang/Object;",
                new IConst(ByteCodeConstants.ICONST, 2, 1, 0));
        TernaryOperator t6 = new TernaryOperator(ByteCodeConstants.TERNARYOP, 1, 1,
                new IConst(ByteCodeConstants.ICONST, 1, 1, 1),
                new IConst(ByteCodeConstants.ICONST, 1, 1, 0),
                s6);
        List<Instruction> list6 = new ArrayList<>(List.of(dup6, t6));
        InitArrayInstructionReconstructor.reconstruct(list6);
        assertEquals(2, list6.size());

        // 7. Valid ternary single-element array, but parent == null (no enclosing instruction using dupLoad)
        DupStore dup7 = new DupStore(ByteCodeConstants.DUPSTORE, 0, 1,
                new ANewArray(Const.ANEWARRAY, 0, 1, 1, new IConst(ByteCodeConstants.ICONST, 0, 1, 1)));
        ArrayStoreInstruction s7 = new ArrayStoreInstruction(Const.AASTORE, 2, 1,
                new DupLoad(ByteCodeConstants.DUPLOAD, 0, 1, dup7),
                new IConst(ByteCodeConstants.ICONST, 2, 1, 0),
                "Ljava/lang/Object;",
                new IConst(ByteCodeConstants.ICONST, 2, 1, 0));
        TernaryOperator t7 = new TernaryOperator(ByteCodeConstants.TERNARYOP, 1, 1,
                new IConst(ByteCodeConstants.ICONST, 1, 1, 1),
                new IConst(ByteCodeConstants.ICONST, 1, 1, 0),
                s7);
        List<Instruction> list7 = new ArrayList<>(List.of(dup7, t7));
        InitArrayInstructionReconstructor.reconstruct(list7);
        assertEquals(2, list7.size());
    }

    @Test
    public void testReplaceRedundantCastVisitorBranches() throws Exception {
        String source = """
                package rrc;

                import java.util.Objects;

                public class Sample {
                    static String use(double d, long l, String s) {
                        return Objects.requireNonNull(s);
                    }

                    static String[] useArray(Class<?> cls) {
                        return null;
                    }
                }
                """;
        byte[] jar = compileToJar("rrc/Sample.java", source, "17", "-g", "rrc");
        ClassFile cf = ClassFileDeserializer.deserialize(new ZipLoader(new ByteArrayInputStream(jar)), "rrc/Sample");
        ConstantPool cp = cf.getConstantPool();
        jd.core.model.classfile.Method use = cf.getMethod("use", "(DJLjava/lang/String;)Ljava/lang/String;");
        assertNotNull(use);

        // Locate Objects.requireNonNull methodref index and String class index in the constant pool.
        int requireNonNullIdx = -1;
        int stringClassIdx = -1;
        int unkTypeSigIdx = -1;
        int intSigIdx = -1;
        for (int i = 1; i < cp.size(); i++) {
            var c = cp.get(i);
            if (c instanceof org.apache.bcel.classfile.ConstantMethodref mr) {
                var nat = cp.getConstantNameAndType(mr.getNameAndTypeIndex());
                if ("requireNonNull".equals(cp.getConstantUtf8(nat.getNameIndex()))) {
                    requireNonNullIdx = i;
                }
            } else if (c instanceof org.apache.bcel.classfile.ConstantClass
                    && "java/lang/String".equals(cp.getConstantClassName(i))) {
                stringClassIdx = i;
            } else if (c instanceof org.apache.bcel.classfile.ConstantUtf8 u) {
                String v = u.getBytes();
                if ("Ljava/lang/String;".equals(v)) {
                    unkTypeSigIdx = i;
                } else if ("D".equals(v)) {
                    intSigIdx = i;
                }
            }
        }
        assertTrue(requireNonNullIdx > 0 && stringClassIdx > 0 && unkTypeSigIdx > 0 && intSigIdx > 0);

        // Create a LocalVariables table where slot 4 has a type-variable signature not declared on `use`
        // (constructor arg order is: index, startPc, length, nameIndex, signatureIndex).
        LocalVariable tvLocal = new LocalVariable(4, 0, 10, 1, unkTypeSigIdx) {
            @Override
            public String getSignature(ConstantPool constants) {
                return "TU;";
            }
        };
        LocalVariables lvs = new LocalVariables(new LocalVariable[] { tvLocal }, null);

        // 1. ALoad argument with undeclared type variable TU; falling back to parameterDescriptorAtSlot (skips D and J)
        ALoad argLoad = new ALoad(Const.ALOAD, 0, 1, 4) {
            @Override
            public String getReturnedSignature(ClassFile classFile, LocalVariables localVariables) {
                return "TU;";
            }
        };
        Invokestatic call = new Invokestatic(Const.INVOKESTATIC, 1, 1, requireNonNullIdx, List.of(argLoad));
        CheckCast cast = new CheckCast(Const.CHECKCAST, 2, 1, stringClassIdx, call);
        ArrayLength parent = new ArrayLength(Const.ARRAYLENGTH, 3, 1, cast);
        ReplaceRedundantCastVisitor visitor = new ReplaceRedundantCastVisitor(cf, lvs, use);
        visitor.visit(parent);

        // 2. Same with a non-ALoad argument (IConst returning non-L/T signature, then CheckCast with null signature)
        IConst nonLoad = new IConst(ByteCodeConstants.ICONST, 0, 1, 0);
        Invokestatic call2 = new Invokestatic(Const.INVOKESTATIC, 1, 1, requireNonNullIdx, List.of(nonLoad));
        CheckCast cast2 = new CheckCast(Const.CHECKCAST, 2, 1, stringClassIdx, call2);
        ArrayLength parent2 = new ArrayLength(Const.ARRAYLENGTH, 3, 1, cast2);
        visitor.visit(parent2);

        // 3. ALoad argument at an out-of-range slot so parameterDescriptorAtSlot returns null
        ALoad badLoad = new ALoad(Const.ALOAD, 0, 1, 99) {
            @Override
            public String getReturnedSignature(ClassFile classFile, LocalVariables localVariables) {
                return "TU;";
            }
        };
        Invokestatic call3 = new Invokestatic(Const.INVOKESTATIC, 1, 1, requireNonNullIdx, List.of(badLoad));
        CheckCast cast3 = new CheckCast(Const.CHECKCAST, 2, 1, stringClassIdx, call3);
        ArrayLength parent3 = new ArrayLength(Const.ARRAYLENGTH, 3, 1, cast3);
        new ReplaceRedundantCastVisitor(cf, lvs, use).visit(parent3);

        // 4. Null LocalVariables guard
        new ReplaceRedundantCastVisitor(cf, null, use).visit(parent);

        // 5. Non-ALoad argument with undeclared type variable signature (hits line 254: return false)
        Instruction tvNonLoad = new Instruction(Const.ACONST_NULL, 0, 1) {
            @Override
            public String getReturnedSignature(ClassFile classFile, LocalVariables localVariables) {
                return "TU;";
            }
        };
        Invokestatic call5 = new Invokestatic(Const.INVOKESTATIC, 1, 1, requireNonNullIdx, List.of(tvNonLoad));
        CheckCast cast5 = new CheckCast(Const.CHECKCAST, 2, 1, stringClassIdx, call5);
        ArrayLength parent5 = new ArrayLength(Const.ARRAYLENGTH, 3, 1, cast5);
        visitor.visit(parent5);

        // 6. Argument returning null signature (hits line 239: return false)
        Instruction nullSigArg = new Instruction(Const.ACONST_NULL, 0, 1) {
            @Override
            public String getReturnedSignature(ClassFile classFile, LocalVariables localVariables) {
                return null;
            }
        };
        Invokestatic call6 = new Invokestatic(Const.INVOKESTATIC, 1, 1, requireNonNullIdx, List.of(nullSigArg));
        CheckCast cast6 = new CheckCast(Const.CHECKCAST, 2, 1, stringClassIdx, call6);
        ArrayLength parent6 = new ArrayLength(Const.ARRAYLENGTH, 3, 1, cast6);
        visitor.visit(parent6);
    }

    @Test
    public void testMissingDependencyBranches() throws Exception {
        String source = """
                package miss;

                public class MissingDepCaller {
                    interface MissingFn {
                        void apply(String s);
                    }

                    interface MissingFn2 {
                        void accept(Integer i);
                    }

                    static class MissingBuilder<T> {
                        static <T> MissingBuilder<T> create() {
                            return new MissingBuilder<>();
                        }
                        MissingBuilder<T> step() {
                            return this;
                        }
                    }

                    static class MissingApi {
                        static void call(MissingFn a) {}
                        static void call(MissingFn2 b) {}
                        static void take(MissingBuilder<String> b) {}
                    }

                    static void run() {
                        MissingApi.call((MissingFn) s -> {});
                        MissingApi.call((MissingFn2) i -> {});
                        MissingApi.take(MissingBuilder.<String>create().step());
                    }
                }
                """;
        // Compile all nested classes, then strip MissingFn/MissingFn2/MissingBuilder/MissingApi from the jar
        // so ClassFileDeserializer returns null when SourceWriterVisitor resolves them.
        Path sources = temporary.newFolder("miss-sources").toPath();
        Path classes = temporary.newFolder("miss-classes").toPath();
        Path file = sources.resolve("miss/MissingDepCaller.java");
        Files.createDirectories(file.getParent());
        Files.writeString(file, source, StandardCharsets.UTF_8);

        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertNotNull(compiler);
        int status = compiler.run(null, null, null, "-g", "-proc:none", "-nowarn", "--release", "17", "-d",
                classes.toString(), file.toString());
        assertEquals(0, status);

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes); Stream<Path> files = Files.walk(classes)) {
            for (Path classFile : (Iterable<Path>) files.filter(Files::isRegularFile).sorted()::iterator) {
                String entry = classes.relativize(classFile).toString().replace('\\', '/');
                if ("miss/MissingDepCaller.class".equals(entry)) {
                    zip.putNextEntry(new ZipEntry(entry));
                    zip.write(Files.readAllBytes(classFile));
                    zip.closeEntry();
                }
            }
        }
        String output = decompile("miss/MissingDepCaller", new ZipLoader(new ByteArrayInputStream(bytes.toByteArray())));
        assertTrue(output, output.contains("MissingApi.call"));
        assertTrue(output, output.contains("MissingApi.take"));

        // Second pass: keep MissingApi in the jar, strip only the functional interfaces so
        // isFunctionalInterface() encounters type == null.
        ByteArrayOutputStream partialBytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(partialBytes); Stream<Path> files = Files.walk(classes)) {
            for (Path classFile : (Iterable<Path>) files.filter(Files::isRegularFile).sorted()::iterator) {
                String entry = classes.relativize(classFile).toString().replace('\\', '/');
                if (!entry.contains("MissingFn")) {
                    zip.putNextEntry(new ZipEntry(entry));
                    zip.write(Files.readAllBytes(classFile));
                    zip.closeEntry();
                }
            }
        }
        String partialOutput = decompile("miss/MissingDepCaller",
                new ZipLoader(new ByteArrayInputStream(partialBytes.toByteArray())));
        assertTrue(partialOutput, partialOutput.contains("MissingApi.call"));
    }

    @Test
    public void testSourceWriterVisitorHelperBranches() throws Exception {
        String source = """
                package swv;

                import java.util.List;
                import java.util.function.Consumer;

                public class HelperSample {
                    interface Two {
                        void a();
                        void b();
                    }

                    static <T> void generic(Consumer<T> c) {}
                    static <T> void genericRaw(Consumer c) {}
                    static void plain(String s) {}
                    static void two(Two t) {}
                    static void run(Runnable r) {}
                }
                """;
        byte[] jar = compileToJar("swv/HelperSample.java", source, "17", "-g", "swv");
        ZipLoader loader = new ZipLoader(new ByteArrayInputStream(jar));
        ClassFile cf = ClassFileDeserializer.deserialize(loader, "swv/HelperSample");
        ClassFile twoCf = ClassFileDeserializer.deserialize(loader, "swv/HelperSample$Two");

        SourceWriterVisitor visitor = new SourceWriterVisitor(loader, null, new ReferenceMap(), new HashSet<>());
        Field cfField = SourceWriterVisitor.class.getDeclaredField("classFile");
        cfField.setAccessible(true);
        cfField.set(visitor, cf);
        Field tmField = SourceWriterVisitor.class.getDeclaredField("typeMaker");
        tmField.setAccessible(true);
        tmField.set(visitor, new TypeMaker(loader));

        Class<?> mrClass = Class.forName("jd.core.process.writer.visitor.SourceWriterVisitor$MethodReference");
        Constructor<?> mrCtor = mrClass.getDeclaredConstructor(String.class, String.class, String.class);
        mrCtor.setAccessible(true);

        // hasTypeVariable(WildcardSuperTypeArgument)
        Method hasTypeVar = SourceWriterVisitor.class.getDeclaredMethod("hasTypeVariable", BaseTypeArgument.class);
        hasTypeVar.setAccessible(true);
        assertFalse((Boolean) hasTypeVar.invoke(null, new WildcardSuperTypeArgument(ObjectType.TYPE_STRING)));

        // resolveOwner with null internalClassName
        Method resolveOwner = SourceWriterVisitor.class.getDeclaredMethod("resolveOwner", mrClass);
        resolveOwner.setAccessible(true);
        assertNull(resolveOwner.invoke(visitor, mrCtor.newInstance(null, "m", "()V")));

        // findDeclaredMethod returning null
        Method findDeclared = SourceWriterVisitor.class.getDeclaredMethod("findDeclaredMethod", ClassFile.class,
                String.class, String.class);
        findDeclared.setAccessible(true);
        assertNull(findDeclared.invoke(null, cf, "doesNotExist", "()V"));

        // singleTypeArgumentOf edge cases
        Method singleTypeArg = SourceWriterVisitor.class.getDeclaredMethod("singleTypeArgumentOf", String.class);
        singleTypeArg.setAccessible(true);
        assertNull(singleTypeArg.invoke(visitor, "Ljava/lang/String;"));
        assertNull(singleTypeArg.invoke(visitor, "Ljava/util/List<*>;"));
        assertNull(singleTypeArg.invoke(visitor, "Ljava/util/List<Ljava/util/List<Ljava/lang/String;>;>;"));

        // isFunctionalInterface edge cases (missing interface + 2 abstract methods)
        Method isFn = SourceWriterVisitor.class.getDeclaredMethod("isFunctionalInterface", String.class);
        isFn.setAccessible(true);
        assertFalse((Boolean) isFn.invoke(visitor, "Ldoes/NotExist;"));
        assertFalse((Boolean) isFn.invoke(visitor, "Lswv/HelperSample$Two;"));
        assertNotNull(twoCf);

        // functionalCastSignature edge cases (missing owner, non-INDY, out-of-range param)
        Method fnCast = SourceWriterVisitor.class.getDeclaredMethod("functionalCastSignature",
                Instruction.class, mrClass, int.class);
        fnCast.setAccessible(true);
        Instruction indy = new Instruction(Const.INVOKEDYNAMIC, 0, 1) {
            @Override
            public String getReturnedSignature(ClassFile classFile, LocalVariables localVariables) {
                return null;
            }
        };
        assertNull(fnCast.invoke(visitor, indy, mrCtor.newInstance("does/NotExist", "m", "(Ljava/util/function/Consumer;)V"), 0));
        assertNull(fnCast.invoke(visitor, indy, mrCtor.newInstance("swv/HelperSample", "generic", "(Ljava/util/function/Consumer;)V"), 5));
        assertNull(fnCast.invoke(visitor, new IConst(ByteCodeConstants.ICONST, 0, 1, 0),
                mrCtor.newInstance("swv/HelperSample", "generic", "(Ljava/util/function/Consumer;)V"), 0));

        // genericFunctionalParameterSignature edge cases (missing method, no generic sig, index >= size, non-generic param)
        Method genFn = SourceWriterVisitor.class.getDeclaredMethod("genericFunctionalParameterSignature",
                ClassFile.class, String.class, String.class, int.class);
        genFn.setAccessible(true);
        assertNull(genFn.invoke(visitor, cf, "missing", "()V", 0));
        assertNull(genFn.invoke(visitor, cf, "plain", "(Ljava/lang/String;)V", 0));
        assertNull(genFn.invoke(visitor, cf, "generic", "(Ljava/util/function/Consumer;)V", 5));
        assertNull(genFn.invoke(visitor, cf, "genericRaw", "(Ljava/util/function/Consumer;)V", 0));

        // FastInstructionListBuilder.hoistDeclarationsSplitBySwitch(list, null)
        Method hoist = FastInstructionListBuilder.class.getDeclaredMethod("hoistDeclarationsSplitBySwitch",
                List.class, LocalVariables.class);
        hoist.setAccessible(true);
        hoist.invoke(null, List.of(), null);

        // SourceWriterVisitor.recordFactoryTypeArgument with parameterIndex >= genericParameters.size()
        Method recordFactory = SourceWriterVisitor.class.getDeclaredMethod("recordFactoryTypeArgument",
                Instruction.class, mrClass, int.class);
        recordFactory.setAccessible(true);
        Invokestatic factory = new Invokestatic(Const.INVOKESTATIC, 0, 1, 0, List.of());
        Instruction chain = new jd.core.model.instruction.bytecode.instruction.Invokevirtual(
                Const.INVOKEVIRTUAL, 1, 1, 0, factory, List.of());
        recordFactory.invoke(visitor, chain,
                mrCtor.newInstance("swv/HelperSample", "generic", "(Ljava/util/function/Consumer;)V"), 5);

        // SourceWriterVisitor.factoryTypeArgumentFor with non-matching target/candidate
        Method factoryArgFor = SourceWriterVisitor.class.getDeclaredMethod("factoryTypeArgumentFor",
                Instruction.class, Invokestatic.class, String.class);
        factoryArgFor.setAccessible(true);
        assertNull(factoryArgFor.invoke(visitor, chain, factory, null));
        assertNull(factoryArgFor.invoke(visitor, chain, factory, "Ljava/lang/String;"));
        assertNull(factoryArgFor.invoke(visitor, factory, factory, "Ljava/util/List<Ljava/lang/String;>;"));

        // SourceWriterVisitor.singleTypeArgumentOf with raw generic class signature
        assertNull(singleTypeArg.invoke(visitor, "Ljava/util/List;"));
        assertNull(singleTypeArg.invoke(visitor, "I"));
    }

    @Test
    public void testCodexReviewRegressions() throws Exception {
        // 1. Ordinary Java 8 constructor whose last parameter class name ends in $1 must NOT have null stripped.
        String ctorSource = """
                package codex;

                public class OrdinaryDollarOne {
                    static class Marker$1 {}

                    static class Base {
                        Base(int n, Marker$1 marker) {}
                    }

                    static class Derived extends Base {
                        Derived() {
                            super(1, null);
                        }
                    }
                }
                """;
        byte[] ctorJar = compileToJar("codex/OrdinaryDollarOne.java", ctorSource, "8", "-g", "codex-ctor");
        String ctorOutput = decompile("codex/OrdinaryDollarOne", new ZipLoader(new ByteArrayInputStream(ctorJar)), "8");
        assertTrue(ctorOutput, ctorOutput.contains("super(1, null)"));

        // 2. Multi-parameter generic method: ((String) choose(s, o)).length() must preserve (String) cast.
        //    Chained factory whose terminal call changes the type parameter must NOT emit <String> on create().
        String genericsSource = """
                package codex;

                import java.util.List;

                public class InferenceAndFactory {
                    static <T> T choose(T a, T b) {
                        return a;
                    }

                    static <T> T firstWithList(T a, List<T> others) {
                        return a;
                    }

                    static int castMustStay(String s, Object o, List<Object> list) {
                        return ((String) choose(s, o)).length() + ((String) firstWithList(s, list)).length();
                    }

                    static class Builder<T> {
                        static <T extends Number> Builder<T> create() {
                            return new Builder<>();
                        }
                        List<String> strings() {
                            return List.of();
                        }
                    }

                    static final List<String> VALUE = Builder.create().strings();
                }
                """;
        byte[] genJar = compileToJar("codex/InferenceAndFactory.java", genericsSource, "17", "-g", "codex-gen");
        String genOutput = decompile("codex/InferenceAndFactory", new ZipLoader(new ByteArrayInputStream(genJar)));
        assertTrue(genOutput, genOutput.contains("((String)choose(s, o)).length()"));
        assertTrue(genOutput, genOutput.contains("((String)firstWithList(s, list)).length()"));
        assertFalse(genOutput, genOutput.contains("<String>create()"));

        // Direct coverage for referencesTypeVariable across wildcard and multi-arg types
        Method refs = ReplaceRedundantCastVisitor.class.getDeclaredMethod("referencesTypeVariable",
                BaseTypeArgument.class, String.class);
        refs.setAccessible(true);
        org.jd.core.v1.model.javasyntax.type.GenericType gtT =
                new org.jd.core.v1.model.javasyntax.type.GenericType("T");
        assertTrue((Boolean) refs.invoke(null,
                new org.jd.core.v1.model.javasyntax.type.WildcardExtendsTypeArgument(gtT), "T"));
        assertTrue((Boolean) refs.invoke(null,
                new WildcardSuperTypeArgument(gtT), "T"));
        assertTrue((Boolean) refs.invoke(null,
                new org.jd.core.v1.model.javasyntax.type.TypeArguments(List.of(ObjectType.TYPE_STRING, gtT)), "T"));
        assertFalse((Boolean) refs.invoke(null, ObjectType.TYPE_STRING, "T"));
        assertFalse((Boolean) refs.invoke(null,
                new org.jd.core.v1.model.javasyntax.type.TypeArguments(List.of(ObjectType.TYPE_STRING)), "T"));

        // Direct coverage for singleGenericTypeArgOwner
        Method singleOwner = SourceWriterVisitor.class.getDeclaredMethod("singleGenericTypeArgOwner",
                org.jd.core.v1.model.javasyntax.type.Type.class, String.class);
        singleOwner.setAccessible(true);
        assertNull(singleOwner.invoke(null, ObjectType.TYPE_STRING, "T"));
        assertNotNull(singleOwner.invoke(null, ObjectType.TYPE_OBJECT.createType(gtT), "T"));
        assertNull(singleOwner.invoke(null, ObjectType.TYPE_OBJECT.createType(gtT), "U"));

        // Direct coverage for chainPropagatesTypeParameter failure paths
        Class<?> mtClass = Class.forName("org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker$MethodTypes");
        Constructor<?> mtCtor = mtClass.getDeclaredConstructor();
        mtCtor.setAccessible(true);
        Object emptyMethodTypes = mtCtor.newInstance();
        Field retField = mtClass.getDeclaredField("returnedType");
        retField.setAccessible(true);
        retField.set(emptyMethodTypes, ObjectType.TYPE_STRING);

        SourceWriterVisitor swv = new SourceWriterVisitor(
                new ZipLoader(new ByteArrayInputStream(genJar)), null, new ReferenceMap(), new HashSet<>());
        Field swvTm = SourceWriterVisitor.class.getDeclaredField("typeMaker");
        swvTm.setAccessible(true);
        swvTm.set(swv, new TypeMaker(new ZipLoader(new ByteArrayInputStream(genJar))));
        Method chainProp = SourceWriterVisitor.class.getDeclaredMethod("chainPropagatesTypeParameter",
                Instruction.class, Invokestatic.class, mtClass, String.class);
        chainProp.setAccessible(true);
        Invokestatic dummyFactory = new Invokestatic(Const.INVOKESTATIC, 0, 1, 0, List.of());
        Invokestatic otherFactory = new Invokestatic(Const.INVOKESTATIC, 1, 1, 0, List.of());
        assertFalse((Boolean) chainProp.invoke(swv, dummyFactory, dummyFactory, emptyMethodTypes, "T"));
        retField.set(emptyMethodTypes, ObjectType.TYPE_OBJECT.createType(gtT));
        assertFalse((Boolean) chainProp.invoke(swv, otherFactory, dummyFactory, emptyMethodTypes, "T"));

        // Chain where owner has no type parameters (Object)
        Instruction badOwnerCall = new jd.core.model.instruction.bytecode.instruction.Invokevirtual(
                Const.INVOKEVIRTUAL, 2, 1, 0, dummyFactory, List.of());
        assertFalse((Boolean) chainProp.invoke(swv, badOwnerCall, dummyFactory, emptyMethodTypes, "T"));

        // Direct coverage for ClassFileAnalyzer.isSyntheticAccessConstructor
        Method isSynth = jd.core.process.analyzer.classfile.ClassFileAnalyzer.class.getDeclaredMethod(
                "isSyntheticAccessConstructor", ClassFile.class, org.apache.bcel.classfile.ConstantNameAndType.class);
        isSynth.setAccessible(true);
        ClassFile derivedCf = ClassFileDeserializer.deserialize(
                new ZipLoader(new ByteArrayInputStream(ctorJar)), "codex/OrdinaryDollarOne$Derived");
        ConstantPool dcp = derivedCf.getConstantPool();
        for (int i = 1; i < dcp.size(); i++) {
            if (dcp.get(i) instanceof org.apache.bcel.classfile.ConstantNameAndType nat
                    && dcp.getConstantUtf8(nat.getSignatureIndex()).endsWith("$1;)V")) {
                assertFalse((Boolean) isSynth.invoke(null, derivedCf, nat));
            }
        }
        // Strip superclass so superClass == null returns true
        byte[] onlySubFull = compileToJar("codex/OnlySub.java", """
                package codex;
                public class OnlySub {
                    static class Marker$1 {}
                    static class Base { Base(Marker$1 m) {} }
                    static class Sub extends Base { Sub() { super(null); } }
                }
                """, "8", "-g", "codex-only");
        ZipLoader emptyLoader = new ZipLoader(new ByteArrayInputStream(new ByteArrayOutputStream().toByteArray()));
        ClassFile onlyDerived = ClassFileDeserializer.deserialize(new ZipLoader(new ByteArrayInputStream(onlySubFull)),
                "codex/OnlySub$Sub");
        ConstantPool ocp = onlyDerived.getConstantPool();
        ClassFile isolatedSub = new ClassFile(onlyDerived.getMajorVersion(), onlyDerived.getMinorVersion(), ocp,
                onlyDerived.getAccessFlags(), onlyDerived.getThisClassIndex(), onlyDerived.getSuperClassIndex(),
                new int[0], new jd.core.model.classfile.Field[0], new jd.core.model.classfile.Method[0],
                new org.apache.bcel.classfile.Attribute[0], emptyLoader);
        for (int i = 1; i < ocp.size(); i++) {
            if (ocp.get(i) instanceof org.apache.bcel.classfile.ConstantNameAndType nat
                    && dcp.size() > 0 && ocp.getConstantUtf8(nat.getSignatureIndex()).endsWith("$1;)V")) {
                assertTrue((Boolean) isSynth.invoke(null, isolatedSub, nat));
            }
        }
    }

    private byte[] compileToJar(String relativePath, String source, String release, String debugFlag, String folder)
            throws IOException {
        Path sources = temporary.newFolder(folder + "-sources").toPath();
        Path classes = temporary.newFolder(folder + "-classes").toPath();
        Path file = sources.resolve(relativePath);
        Files.createDirectories(file.getParent());
        Files.writeString(file, source, StandardCharsets.UTF_8);

        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertNotNull("A JDK is needed to compile the source", compiler);
        int status = compiler.run(null, null, null, debugFlag, "-proc:none", "-nowarn", "--release", release, "-d",
                classes.toString(), file.toString());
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
