package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

import org.apache.bcel.Const;
import org.apache.bcel.classfile.Attribute;
import org.apache.bcel.classfile.Constant;
import org.apache.bcel.classfile.ConstantClass;
import org.apache.bcel.classfile.ConstantFieldref;
import org.apache.bcel.classfile.ConstantNameAndType;
import org.apache.bcel.classfile.ConstantUtf8;
import org.apache.bcel.classfile.EnclosingMethod;
import org.jd.core.v1.api.loader.Loader;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import jd.core.model.classfile.ClassFile;
import jd.core.model.classfile.ConstantPool;
import jd.core.model.classfile.LocalVariables;
import jd.core.model.instruction.bytecode.ByteCodeConstants;
import jd.core.model.instruction.bytecode.instruction.ALoad;
import jd.core.model.instruction.bytecode.instruction.BinaryOperatorInstruction;
import jd.core.model.instruction.bytecode.instruction.BranchInstruction;
import jd.core.model.instruction.bytecode.instruction.ConditionalBranchInstruction;
import jd.core.model.instruction.bytecode.instruction.DupStore;
import jd.core.model.instruction.bytecode.instruction.GetField;
import jd.core.model.instruction.bytecode.instruction.IConst;
import jd.core.model.instruction.bytecode.instruction.ILoad;
import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.bytecode.instruction.PutField;
import jd.core.model.instruction.bytecode.instruction.ReturnInstruction;
import jd.core.process.analyzer.classfile.AccessorAnalyzer;
import jd.core.process.analyzer.instruction.bytecode.ComparisonInstructionAnalyzer;
import jd.core.process.deserializer.ClassFileDeserializer;
import jd.core.process.writer.SignatureWriter;

/**
 * Targeted branch coverage tests for PR #559 defensive guards and Qodo review fixes.
 */
public class Pr559BranchCoverageTest extends AbstractTestCase {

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
    public void testAccessorAnalyzerPutFieldDupOperator() throws Exception {
        Method putFieldDup = AccessorAnalyzer.class.getDeclaredMethod(
                "putFieldDupOperator", List.class, PutField.class);
        putFieldDup.setAccessible(true);

        ALoad recv0 = new ALoad(Const.ALOAD, 0, 1, 0);
        ALoad recv1 = new ALoad(Const.ALOAD, 0, 1, 1);
        ILoad val = new ILoad(Const.ILOAD, 0, 1, 1);
        IConst one = new IConst(Const.ICONST_1, 0, 1, 1);

        PutField pf = new PutField(Const.PUTFIELD, 0, 1, 5, recv0, val);
        GetField gfSame = new GetField(Const.GETFIELD, 0, 1, 5, recv0);
        GetField gfDiffField = new GetField(Const.GETFIELD, 0, 1, 6, recv0);
        GetField gfDiffRecv = new GetField(Const.GETFIELD, 0, 1, 5, recv1);
        GetField gfNonLoadRecv = new GetField(Const.GETFIELD, 0, 1, 5, one);
        PutField pfNonLoadRecv = new PutField(Const.PUTFIELD, 0, 1, 5, one, val);

        // Non-DUPSTORE first instruction
        assertEquals("<invalid>", putFieldDup.invoke(null, List.of(one, pf), pf));

        // Matching GetField & matching receiver
        BinaryOperatorInstruction boiMatch = new BinaryOperatorInstruction(
                ByteCodeConstants.BINARYOP, 0, 1, 1, "I", "+", gfSame, one);
        assertEquals("+=", putFieldDup.invoke(null, List.of(new DupStore(ByteCodeConstants.DUPSTORE, 0, 1, boiMatch)), pf));

        // Mismatched field index
        BinaryOperatorInstruction boiDiffField = new BinaryOperatorInstruction(
                ByteCodeConstants.BINARYOP, 0, 1, 1, "I", "+", gfDiffField, one);
        assertEquals("<invalid>", putFieldDup.invoke(null, List.of(new DupStore(ByteCodeConstants.DUPSTORE, 0, 1, boiDiffField)), pf));

        // Mismatched receiver load slot
        BinaryOperatorInstruction boiDiffRecv = new BinaryOperatorInstruction(
                ByteCodeConstants.BINARYOP, 0, 1, 1, "I", "+", gfDiffRecv, one);
        assertEquals("<invalid>", putFieldDup.invoke(null, List.of(new DupStore(ByteCodeConstants.DUPSTORE, 0, 1, boiDiffRecv)), pf));

        // Non-LoadInstruction receivers
        BinaryOperatorInstruction boiNonLoad = new BinaryOperatorInstruction(
                ByteCodeConstants.BINARYOP, 0, 1, 1, "I", "+", gfNonLoadRecv, one);
        assertEquals("<invalid>", putFieldDup.invoke(null, List.of(new DupStore(ByteCodeConstants.DUPSTORE, 0, 1, boiNonLoad)), pf));
        assertEquals("<invalid>", putFieldDup.invoke(null, List.of(new DupStore(ByteCodeConstants.DUPSTORE, 0, 1, boiMatch)), pfNonLoadRecv));

        // Direct LoadInstruction value (simple assignment accessor)
        assertNull(putFieldDup.invoke(null, List.of(new DupStore(ByteCodeConstants.DUPSTORE, 0, 1, val)), pf));

        // Other non-LoadInstruction, non-BinaryOperator value
        assertEquals("<invalid>", putFieldDup.invoke(null, List.of(new DupStore(ByteCodeConstants.DUPSTORE, 0, 1, one)), pf));

        // Non-GetField left operand on BinaryOperatorInstruction
        BinaryOperatorInstruction boiNoGetField = new BinaryOperatorInstruction(
                ByteCodeConstants.BINARYOP, 0, 1, 1, "I", "+", one, one);
        assertEquals("<invalid>", putFieldDup.invoke(null, List.of(new DupStore(ByteCodeConstants.DUPSTORE, 0, 1, boiNoGetField)), pf));

        // Exercise searchPutFieldAccessor case 3 rejection paths
        Method searchPutField = AccessorAnalyzer.class.getDeclaredMethod(
                "searchPutFieldAccessor", ClassFile.class, jd.core.model.classfile.Method.class);
        searchPutField.setAccessible(true);

        org.apache.bcel.classfile.Method dummyBcel = new org.apache.bcel.classfile.Method(0, 0, 0, new Attribute[0], null);
        jd.core.model.classfile.Method badReturn = new jd.core.model.classfile.Method(dummyBcel);
        badReturn.setInstructions(List.of(new DupStore(ByteCodeConstants.DUPSTORE, 0, 1, val), pf, one));
        assertFalse((boolean) searchPutField.invoke(null, null, badReturn));

        jd.core.model.classfile.Method badPut = new jd.core.model.classfile.Method(dummyBcel);
        badPut.setInstructions(List.of(new DupStore(ByteCodeConstants.DUPSTORE, 0, 1, val), one,
                new ReturnInstruction(ByteCodeConstants.XRETURN, 0, 1, val, "I")));
        assertFalse((boolean) searchPutField.invoke(null, null, badPut));

        jd.core.model.classfile.Method badDup = new jd.core.model.classfile.Method(dummyBcel);
        badDup.setInstructions(List.of(one, pf, new ReturnInstruction(ByteCodeConstants.XRETURN, 0, 1, val, "I")));
        assertFalse((boolean) searchPutField.invoke(null, null, badDup));
    }

    private static BranchInstruction branch(int opcode, int offset, int lineNumber, int branch) {
        return new ConditionalBranchInstruction(opcode, offset, lineNumber, ByteCodeConstants.CMP_EQ, branch);
    }

    @Test
    public void testComparisonInstructionAnalyzerSubJumpGuards() throws Exception {
        Method analyze = ComparisonInstructionAnalyzer.class.getDeclaredMethod(
                "analyzeLastTestBlock", List.class);
        analyze.setAccessible(true);

        // Size <= 1 returns early
        List<Instruction> single = new ArrayList<>();
        single.add(branch(Const.IFEQ, 0, 1, 10));
        analyze.invoke(null, single);
        assertEquals(1, single.size());

        // Forward jump, startIndex > 1, single sub-branch stopped at firstJumpOffset -> no infinite loop
        List<Instruction> forwardSingle = new ArrayList<>();
        forwardSingle.add(branch(Const.IFEQ, 0, 1, 10));
        forwardSingle.add(branch(Const.IFEQ, 2, 1, 10));
        forwardSingle.add(branch(Const.IFNE, 4, 1, 8));
        forwardSingle.add(branch(Const.IFEQ, 12, 1, 20));
        forwardSingle.add(branch(Const.IFEQ, 16, 1, 24));
        analyze.invoke(null, forwardSingle);
        assertFalse(forwardSingle.isEmpty());

        // Forward jump, startIndex > 1, two sub-branches stopped at firstJumpOffset
        List<Instruction> forwardTwo = new ArrayList<>();
        forwardTwo.add(branch(Const.IFEQ, 0, 1, 10));
        forwardTwo.add(branch(Const.IFEQ, 2, 1, 10));
        forwardTwo.add(branch(Const.IFNE, 4, 1, 8));
        forwardTwo.add(branch(Const.IFNE, 6, 1, 8));
        forwardTwo.add(branch(Const.IFEQ, 12, 1, 20));
        forwardTwo.add(branch(Const.IFEQ, 16, 1, 24));
        analyze.invoke(null, forwardTwo);
        assertFalse(forwardTwo.isEmpty());

        // Forward jump, startIndex == 1, splitAtFirstJump = true
        List<Instruction> forwardAtOne = new ArrayList<>();
        forwardAtOne.add(branch(Const.IFEQ, 0, 1, 10));
        forwardAtOne.add(branch(Const.IFNE, 4, 1, 8));
        forwardAtOne.add(branch(Const.IFEQ, 12, 1, 20));
        forwardAtOne.add(branch(Const.IFEQ, 16, 1, 24));
        analyze.invoke(null, forwardAtOne);
        assertFalse(forwardAtOne.isEmpty());
    }

    @Test
    public void testSignatureWriterFallbackPaths() throws Exception {
        Method resolveParent = SignatureWriter.class.getDeclaredMethod(
                "resolveSupertype", Loader.class, ClassFile.class, String.class);
        resolveParent.setAccessible(true);

        Method isAccessible = SignatureWriter.class.getDeclaredMethod(
                "isAccessibleInnerClass", Loader.class, ClassFile.class, String.class);
        isAccessible.setAccessible(true);

        Loader throwingLoader = new Loader() {
            @Override
            public boolean canLoad(String internalName) {
                return true;
            }
            @Override
            public byte[] load(String internalName) {
                throw new RuntimeException("boom");
            }
        };
        Loader nullLoader = new Loader() {
            @Override
            public boolean canLoad(String internalName) {
                return false;
            }
            @Override
            public byte[] load(String internalName) {
                return null;
            }
        };

        ClassFile cf = compileSingleClass("SigHost", "public class SigHost { private static class Priv {} static class Pkg {} }");
        assertNull(resolveParent.invoke(null, throwingLoader, cf, "does/NotExist"));
        assertFalse((boolean) isAccessible.invoke(null, nullLoader, cf, "does/NotExist"));
        assertFalse((boolean) isAccessible.invoke(null, throwingLoader, cf, "does/NotExist"));

        Loader pkgLoader = compileToZipLoader("SigPkg", "public class SigPkg { private static class Priv {} static class Pkg {} }");
        ClassFile host = ClassFileDeserializer.deserialize(pkgLoader, "SigPkg");
        assertTrue((boolean) isAccessible.invoke(null, pkgLoader, host, "SigPkg$Priv"));
        assertTrue((boolean) isAccessible.invoke(null, pkgLoader, host, "SigPkg$Pkg"));
    }

    @Test
    public void testClassFileHelperBranches() throws Exception {
        ClassFile cf = compileSingleClass("CfHost", "public class CfHost { int x; int m() { return x; } }");

        Method readsSynthetic = ClassFile.class.getDeclaredMethod("readsSyntheticFieldsOrCapturedParam", Set.class);
        readsSynthetic.setAccessible(true);
        Method readsAnyField = ClassFile.class.getDeclaredMethod("readsAnySyntheticField", byte[].class, Set.class);
        readsAnyField.setAccessible(true);
        Method findEnclosingSig = ClassFile.class.getDeclaredMethod(
                "findEnclosingMethodSignature", ClassFile.class, String.class, String.class);
        findEnclosingSig.setAccessible(true);
        Method refsEnclosing = ClassFile.class.getDeclaredMethod("referencesEnclosingMethodTypeParameter");
        refsEnclosing.setAccessible(true);
        Method hasFieldSig = ClassFile.class.getDeclaredMethod("referencesFieldTypeParameters", Set.class);
        hasFieldSig.setAccessible(true);
        Method hasMethodSig = ClassFile.class.getDeclaredMethod("referencesMethodTypeParameters", Set.class);
        hasMethodSig.setAccessible(true);

        // Empty syntheticFields short-circuits readsAnySyntheticField
        assertFalse((boolean) readsAnyField.invoke(cf, new byte[] { (byte) Const.GETFIELD, 0, 1 }, Collections.emptySet()));

        // GETFIELD hitting synthetic field returns true
        ConstantPool cp = cf.getConstantPool();
        int fieldRefIdx = findFieldRefIndex(cf, "CfHost", "x", "I");
        assertTrue("Expected CONSTANT_Fieldref for CfHost.x", fieldRefIdx > 0);
        byte[] code = {
                (byte) Const.GETFIELD,
                (byte) ((fieldRefIdx >> 8) & 0xFF),
                (byte) (fieldRefIdx & 0xFF)
        };
        assertTrue((boolean) readsAnyField.invoke(cf, code, Set.of("x:I")));

        // Null methods / fields branches
        Field methodsField = ClassFile.class.getDeclaredField("methods");
        methodsField.setAccessible(true);
        Field fieldsField = ClassFile.class.getDeclaredField("fields");
        fieldsField.setAccessible(true);
        Field attrsField = ClassFile.class.getSuperclass().getDeclaredField("attributes");
        attrsField.setAccessible(true);

        Object savedMethods = methodsField.get(cf);
        Object savedFields = fieldsField.get(cf);
        Object savedAttrs = attrsField.get(cf);
        try {
            methodsField.set(cf, null);
            fieldsField.set(cf, null);
            assertFalse((boolean) readsSynthetic.invoke(cf, Set.of("x:I")));
            assertNull(findEnclosingSig.invoke(null, cf, "m", "()V"));
            assertFalse((boolean) hasFieldSig.invoke(cf, Set.of("T")));
            assertFalse((boolean) hasMethodSig.invoke(cf, Set.of("T")));

            // EnclosingMethod with enclosingMethodIndex == 0
            java.lang.reflect.Constructor<EnclosingMethod> emCtor = EnclosingMethod.class.getDeclaredConstructor(
                    int.class, int.class, int.class, int.class, org.apache.bcel.classfile.ConstantPool.class);
            emCtor.setAccessible(true);
            Attribute[] emZero = {
                    emCtor.newInstance(0, 4, 1, 0, new org.apache.bcel.classfile.ConstantPool(new Constant[1]))
            };
            attrsField.set(cf, emZero);
            assertFalse((boolean) refsEnclosing.invoke(cf));

            // Method with null code and method not found in outer
            jd.core.model.classfile.Method nullCodeMethod = new jd.core.model.classfile.Method(
                    new org.apache.bcel.classfile.Method(0, 0, 0, new Attribute[0], null));
            methodsField.set(cf, new jd.core.model.classfile.Method[] { nullCodeMethod });
            assertFalse((boolean) readsSynthetic.invoke(cf, Set.of("x:I")));
        } finally {
            methodsField.set(cf, savedMethods);
            fieldsField.set(cf, savedFields);
            attrsField.set(cf, savedAttrs);
        }

        // LocalVariables with generic signature check
        LocalVariables lvs = new LocalVariables();
        assertFalse(lvs.hasGenericSignatures());
        // Signature attribute index check on ClassFile
        assertNull(findEnclosingSig.invoke(null, cf, "missing", "()V"));
        assertTrue(cp.size() > 0);
    }

    @Test
    public void testForEachAndRedundantCastCoverage() throws Exception {
        String source = """
                import java.util.ArrayList;
                import java.util.List;

                public class CastAndLoopCov {
                    public interface Supplier {
                        List<String> getList();
                    }

                    public static void loopRawCast(Supplier s) {
                        for (Object o : (List)s.getList()) {
                            System.out.println(o);
                        }
                    }

                    public static void loopGenericVar(Object raw) {
                        for (List<String> inner : (List<List<String>>)raw) {
                            System.out.println(inner.size());
                        }
                    }

                    public static <T> void twoParamsSameTypeVar(T a, T b) {
                        System.out.println(a);
                        System.out.println(b);
                    }

                    public interface Factory<T> {
                        T get();
                    }

                    public static <T extends CharSequence> void callTwoParams(Factory<T> f) {
                        twoParamsSameTypeVar((CharSequence)f.get(), f.get());
                    }

                    public static class ProtectedHolder {
                        protected static class ProtInner {}
                        public static final List<String> SRC = new ArrayList<>();
                        public static final Object OTHER = SRC;
                    }
                }
                """;

        Loader loader = compileToZipLoader("CastAndLoopCov", source);
        assertFalse(decompile("CastAndLoopCov", loader).isEmpty());
        assertFalse(decompile("CastAndLoopCov$ProtectedHolder", loader).isEmpty());
    }

    private ClassFile compileSwvHost() throws IOException {
        Loader loader = compileToZipLoader("SwvHost", """
                import java.util.function.Consumer;
                public class SwvHost<T> {
                    public static class StaticInner {}
                    public class Inner {}
                    public void withConsumer(Class<T> type, Consumer<? super T> action) {}
                }
                """);
        return ClassFileDeserializer.deserialize(loader, "SwvHost");
    }

    private jd.core.process.writer.visitor.SourceWriterVisitor newVisitorFor(ClassFile cf) throws Exception {
        jd.core.process.writer.visitor.SourceWriterVisitor visitor =
                new jd.core.process.writer.visitor.SourceWriterVisitor(
                        cf.getLoader(), null, new jd.core.model.reference.ReferenceMap(), Collections.emptySet());
        Field cfField = jd.core.process.writer.visitor.SourceWriterVisitor.class.getDeclaredField("classFile");
        cfField.setAccessible(true);
        Field cpField = jd.core.process.writer.visitor.SourceWriterVisitor.class.getDeclaredField("constants");
        cpField.setAccessible(true);
        Field flagsField = jd.core.process.writer.visitor.SourceWriterVisitor.class.getDeclaredField("methodAccessFlags");
        flagsField.setAccessible(true);
        Field methodField = jd.core.process.writer.visitor.SourceWriterVisitor.class.getDeclaredField("currentMethod");
        methodField.setAccessible(true);

        cfField.set(visitor, cf);
        cpField.set(visitor, cf.getConstantPool());
        flagsField.set(visitor, 0);
        methodField.set(visitor, null);
        return visitor;
    }

    @Test
    public void testSourceWriterVisitorTypeVariableHelpers() throws Exception {
        ClassFile host = compileSwvHost();
        ClassFile staticInner = ClassFileDeserializer.deserialize(host.getLoader(), "SwvHost$StaticInner");
        jd.core.process.writer.visitor.SourceWriterVisitor visitor = newVisitorFor(host);

        Field cfField = jd.core.process.writer.visitor.SourceWriterVisitor.class.getDeclaredField("classFile");
        cfField.setAccessible(true);
        Field flagsField = jd.core.process.writer.visitor.SourceWriterVisitor.class.getDeclaredField("methodAccessFlags");
        flagsField.setAccessible(true);

        Method eraseIfUndec = jd.core.process.writer.visitor.SourceWriterVisitor.class
                .getDeclaredMethod("eraseIfUndeclaredTypeVariable", String.class);
        eraseIfUndec.setAccessible(true);
        assertNull(eraseIfUndec.invoke(visitor, (Object) null));
        assertEquals("Ljava/lang/String;", eraseIfUndec.invoke(visitor, "Ljava/lang/String;"));
        assertEquals("Ljava/util/List<Ljava/lang/String>", eraseIfUndec.invoke(visitor, "Ljava/util/List<Ljava/lang/String>"));
        assertEquals("Ljava/util/List;", eraseIfUndec.invoke(visitor, "Ljava/util/List<TU;>;"));
        assertEquals("Ljava/util/List<TT;>;", eraseIfUndec.invoke(visitor, "Ljava/util/List<TT;>;"));

        Method inCurrentMethod = jd.core.process.writer.visitor.SourceWriterVisitor.class
                .getDeclaredMethod("isTypeVariableInCurrentMethod", String.class);
        inCurrentMethod.setAccessible(true);
        assertFalse((boolean) inCurrentMethod.invoke(visitor, "T"));

        Method inEnclosing = jd.core.process.writer.visitor.SourceWriterVisitor.class
                .getDeclaredMethod("isTypeVariableInEnclosingTypes", String.class, boolean.class);
        inEnclosing.setAccessible(true);
        assertTrue((boolean) inEnclosing.invoke(visitor, "T", true));
        assertFalse((boolean) inEnclosing.invoke(visitor, "MISSING", true));

        flagsField.set(visitor, Const.ACC_STATIC);
        assertFalse((boolean) inEnclosing.invoke(visitor, "T", false));

        cfField.set(visitor, staticInner);
        assertFalse((boolean) inEnclosing.invoke(visitor, "T", true));

        Method declaresTp = jd.core.process.writer.visitor.SourceWriterVisitor.class
                .getDeclaredMethod("declaresMethodTypeParameter", String.class, String.class);
        declaresTp.setAccessible(true);
        assertFalse((boolean) declaresTp.invoke(null, "()V", "T"));
        assertFalse((boolean) declaresTp.invoke(null, "<T:Ljava/lang/Object;>", "T"));
        assertTrue((boolean) declaresTp.invoke(null, "<T:Ljava/lang/Object;>()V", "T"));
        assertTrue((boolean) declaresTp.invoke(null, "<T:Ljava/lang/Object;U:Ljava/lang/Number;>()V", "U"));
        assertFalse((boolean) declaresTp.invoke(null, "<T:Ljava/lang/Object;>()V", "Z"));

        Method inEnclosingMethod = jd.core.process.writer.visitor.SourceWriterVisitor.class
                .getDeclaredMethod("isTypeVariableDeclaredInEnclosingMethod", ClassFile.class, String.class);
        inEnclosingMethod.setAccessible(true);
        assertFalse((boolean) inEnclosingMethod.invoke(visitor, host, "T"));
        assertFalse((boolean) inEnclosingMethod.invoke(visitor, staticInner, "T"));
    }

    @Test
    public void testSourceWriterVisitorParameterHelpers() throws Exception {
        ClassFile host = compileSwvHost();
        jd.core.process.writer.visitor.SourceWriterVisitor visitor = newVisitorFor(host);

        Field flagsField = jd.core.process.writer.visitor.SourceWriterVisitor.class.getDeclaredField("methodAccessFlags");
        flagsField.setAccessible(true);
        Field methodField = jd.core.process.writer.visitor.SourceWriterVisitor.class.getDeclaredField("currentMethod");
        methodField.setAccessible(true);

        Method paramAtSlot = jd.core.process.writer.visitor.SourceWriterVisitor.class
                .getDeclaredMethod("parameterSignatureAtSlot", String.class, int.class);
        paramAtSlot.setAccessible(true);
        assertEquals("J", paramAtSlot.invoke(visitor, "(JDLjava/lang/String;)V", 1));
        assertEquals("D", paramAtSlot.invoke(visitor, "(JDLjava/lang/String;)V", 3));
        assertEquals("Ljava/lang/String;", paramAtSlot.invoke(visitor, "(JDLjava/lang/String;)V", 5));
        assertNull(paramAtSlot.invoke(visitor, "(JD)V", 9));
        flagsField.set(visitor, Const.ACC_STATIC);
        assertEquals("I", paramAtSlot.invoke(visitor, "(I)V", 0));

        Method isRef = jd.core.process.writer.visitor.SourceWriterVisitor.class
                .getDeclaredMethod("isReferenceSignature", String.class);
        isRef.setAccessible(true);
        assertTrue((boolean) isRef.invoke(null, "Ljava/lang/Object;"));
        assertTrue((boolean) isRef.invoke(null, "[I"));
        assertTrue((boolean) isRef.invoke(null, "TT;"));
        assertFalse((boolean) isRef.invoke(null, "I"));

        Method containsLambda = jd.core.process.writer.visitor.SourceWriterVisitor.class
                .getDeclaredMethod("containsLambdaArg", List.class);
        containsLambda.setAccessible(true);
        assertFalse((boolean) containsLambda.invoke(null, Collections.emptyList()));
        assertFalse((boolean) containsLambda.invoke(null, List.of(new IConst(Const.ICONST_1, 0, 1, 1))));

        Method hasContra = jd.core.process.writer.visitor.SourceWriterVisitor.class
                .getDeclaredMethod("hasContravariantSiblingArg",
                        List.class, List.class, int.class, int.class, String.class);
        hasContra.setAccessible(true);
        jd.core.model.classfile.Method withConsumer = null;
        for (jd.core.model.classfile.Method m : host.getMethods()) {
            if ("withConsumer".equals(m.getName(host.getConstantPool()))) {
                withConsumer = m;
                break;
            }
        }
        assertNotNull("Expected withConsumer method on SwvHost", withConsumer);
        flagsField.set(visitor, 0);
        methodField.set(visitor, withConsumer);
        ALoad argType = new ALoad(Const.ALOAD, 0, 1, 1);
        ALoad argAction = new ALoad(Const.ALOAD, 0, 1, 2);
        assertTrue((boolean) hasContra.invoke(visitor,
                List.of("LSwvHost;", "Ljava/lang/Class<TT;>;", "Ljava/util/function/Consumer<-TT;>;"),
                List.of(argType, argAction), 1, 1, "-TT;"));
        assertFalse((boolean) hasContra.invoke(visitor,
                List.of("LSwvHost;", "Ljava/lang/Class<TT;>;"),
                List.of(argType, argAction), 1, 1, "-TT;"));
    }

    private static Object invokeHelper(Class<?> owner, Object target, String name,
            Class<?>[] types, Object... args) throws Exception {
        Method method = owner.getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method.invoke(target, args);
    }

    private static void setHelperField(Class<?> owner, Object target, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static jd.core.model.classfile.Method namedMethod(ClassFile cf, String name) {
        for (jd.core.model.classfile.Method m : cf.getMethods()) {
            if (name.equals(m.getName(cf.getConstantPool()))) {
                return m;
            }
        }
        throw new AssertionError("Missing method " + name);
    }

    @Test
    public void testLocalClassGenericCaptureAndFieldReads() throws Exception {
        Loader loader = compileToZipLoader("CaptureHost", """
                import java.util.List;
                public interface CaptureHost<T> {
                    default <U, V> Object generic() {
                        class Local { U field; V method() { return null; } }
                        return new Local();
                    }
                    static Object plain() {
                        class Local { int field; int method() { return field; } }
                        return new Local();
                    }
                    static <U> Object independent() {
                        class Independent { int method() { return 1; } }
                        return new Independent();
                    }
                    class Holder {
                        int x;
                        int read(Holder other, Foreign foreign) { return x + other.x + foreign.x; }
                        void localSignature() { List<String> list = null; System.out.println(list); }
                    }
                    class Foreign { int x; }
                }
                """);
        ClassFile host = ClassFileDeserializer.deserialize(loader, "CaptureHost");
        ClassFile generic = ClassFileDeserializer.deserialize(loader, "CaptureHost$1Local");
        ClassFile plain = ClassFileDeserializer.deserialize(loader, "CaptureHost$2Local");
        ClassFile independent = ClassFileDeserializer.deserialize(loader, "CaptureHost$1Independent");
        ClassFile holder = ClassFileDeserializer.deserialize(loader, "CaptureHost$Holder");
        generic.setOuterClass(host);
        plain.setOuterClass(host);
        independent.setOuterClass(host);
        Class<?> cf = ClassFile.class;
        Class<?>[] none = {};
        assertTrue((boolean) invokeHelper(cf, generic, "referencesEnclosingMethodTypeParameter", none));
        assertFalse((boolean) invokeHelper(cf, independent, "referencesEnclosingMethodTypeParameter", none));
        assertFalse((boolean) invokeHelper(cf, holder, "referencesEnclosingMethodTypeParameter", none));
        assertFalse((boolean) invokeHelper(cf, plain, "referencesFieldTypeParameters", new Class<?>[] {Set.class}, Set.of("U")));
        assertFalse((boolean) invokeHelper(cf, plain, "referencesMethodTypeParameters", new Class<?>[] {Set.class}, Set.of("V")));
        assertTrue((boolean) invokeHelper(cf, generic, "referencesMethodTypeParameters", new Class<?>[] {Set.class}, Set.of("V")));
        assertFalse((boolean) invokeHelper(cf, holder, "referencesMethodTypeParameters", new Class<?>[] {Set.class}, Set.of("V")));
        // The JVM descriptor alone is not a generic signature: this local type can be promoted.
        assertTrue(independent.isLocalNamedStaticType());
        assertFalse(generic.isLocalNamedStaticType());
        assertTrue((boolean) invokeHelper(cf, independent, "isNonCapturingLocalClass", none));
        assertFalse((boolean) invokeHelper(cf, generic, "isNonCapturingLocalClass", none));
        assertFalse((boolean) invokeHelper(cf, host, "isNonCapturingLocalClass", none));
        plain.setInnerClassFiles(List.of(holder));
        assertFalse((boolean) invokeHelper(cf, plain, "isNonCapturingLocalClass", none));
        assertFalse((boolean) invokeHelper(cf, plain, "referencesEnclosingMethodTypeParameter", none));

        int own = findFieldRefIndex(holder, "CaptureHost$Holder", "x", "I");
        int foreign = findFieldRefIndex(holder, "CaptureHost$Foreign", "x", "I");
        assertTrue(own > 0 && foreign > 0);
        Class<?>[] reads = {byte[].class, Set.class};
        for (int index : new int[] {0, holder.getConstantPool().size(), holder.getThisClassIndex(), foreign}) {
            assertFalse((boolean) invokeHelper(cf, holder, "readsAnySyntheticField", reads,
                    fieldRead(index), Set.of("x:I")));
        }
        assertFalse((boolean) invokeHelper(cf, holder, "readsAnySyntheticField", reads,
                fieldRead(own), Set.of("other:I")));
        assertTrue((boolean) invokeHelper(cf, holder, "readsAnySyntheticField", reads,
                fieldRead(own), Set.of("x:I")));
        assertTrue((boolean) invokeHelper(cf, null, "usesCapturedConstructorParam",
                new Class<?>[] {byte[].class, ConstantPool.class}, new byte[] {(byte) Const.ALOAD_1}, holder.getConstantPool()));
    }

    @Test
    public void testDiscardedEnclosingInstanceNullCheckIsNotACapture() throws Exception {
        ClassFile cf = compileSingleClass("NullCheckHost", "public class NullCheckHost {}");
        ConstantPool cp = cf.getConstantPool();
        int nullCheck = addMethodRef(cp, "java/util/Objects", "requireNonNull",
                "(Ljava/lang/Object;)Ljava/lang/Object;");
        int otherOwner = addMethodRef(cp, "NullCheckHost", "requireNonNull",
                "(Ljava/lang/Object;)Ljava/lang/Object;");
        int otherName = addMethodRef(cp, "java/util/Objects", "nonNull", "(Ljava/lang/Object;)Z");
        int otherDescriptor = addMethodRef(cp, "java/util/Objects", "requireNonNull",
                "(Ljava/lang/Object;Ljava/lang/String;)Ljava/lang/Object;");
        Class<?>[] types = {byte[].class, ConstantPool.class};
        byte[] prologue = discardedNullCheck(nullCheck);
        assertFalse((boolean) invokeHelper(ClassFile.class, null, "usesCapturedConstructorParam",
                types, prologue, cp));

        // A real later load must still prevent promotion.
        byte[] withCapture = java.util.Arrays.copyOf(prologue, prologue.length + 1);
        withCapture[prologue.length] = (byte) Const.ALOAD_1;
        assertTrue((boolean) invokeHelper(ClassFile.class, null, "usesCapturedConstructorParam",
                types, withCapture, cp));

        // Only the exact discarded invocation of Objects.requireNonNull(Object) is ignored.
        for (int index : new int[] {0, cp.size(), cf.getThisClassIndex(), otherOwner, otherName, otherDescriptor}) {
            assertTrue((boolean) invokeHelper(ClassFile.class, null, "usesCapturedConstructorParam",
                    types, discardedNullCheck(index), cp));
        }
        byte[] retainedResult = prologue.clone();
        retainedResult[6] = (byte) Const.ARETURN;
        assertTrue((boolean) invokeHelper(ClassFile.class, null, "usesCapturedConstructorParam",
                types, retainedResult, cp));
        byte[] differentOpcode = prologue.clone();
        differentOpcode[1] = (byte) Const.NOP;
        assertTrue((boolean) invokeHelper(ClassFile.class, null, "usesCapturedConstructorParam",
                types, differentOpcode, cp));
        differentOpcode = prologue.clone();
        differentOpcode[2] = (byte) Const.INVOKEVIRTUAL;
        assertTrue((boolean) invokeHelper(ClassFile.class, null, "usesCapturedConstructorParam",
                types, differentOpcode, cp));
        differentOpcode = prologue.clone();
        differentOpcode[5] = (byte) Const.NOP;
        assertTrue((boolean) invokeHelper(ClassFile.class, null, "usesCapturedConstructorParam",
                types, differentOpcode, cp));
        assertTrue((boolean) invokeHelper(ClassFile.class, null, "usesCapturedConstructorParam",
                types, java.util.Arrays.copyOf(prologue, 6), cp));
    }

    private static int addMethodRef(ConstantPool cp, String owner, String name, String descriptor) {
        return cp.addConstantMethodref(cp.addConstantClass(cp.addConstantUtf8(owner)),
                cp.addConstantNameAndType(cp.addConstantUtf8(name), cp.addConstantUtf8(descriptor)));
    }

    private static byte[] discardedNullCheck(int methodRef) {
        return new byte[] {(byte) Const.ALOAD_1, (byte) Const.DUP, (byte) Const.INVOKESTATIC,
                (byte) (methodRef >>> 8), (byte) methodRef, (byte) Const.POP, (byte) Const.POP};
    }

    @Test
    public void testUnrelatedGenericLocalClassCanBePromotedAndRecompiled() throws Exception {
        Loader loader = compileToZipLoader("IndependentHost", """
                import java.util.List;
                public interface IndependentHost<T> {
                    default int use() {
                        class Local {
                            List<String> values = List.of("value");
                            <T extends Comparable<T>> T identity(T value) { return value; }
                            int size() {
                                List<Integer> numbers = List.of(1);
                                return values.size() + numbers.size();
                            }
                        }
                        Local local = new Local();
                        return local.size() + local.identity("x").length();
                    }
                }
                """);
        ClassFile host = ClassFileDeserializer.deserialize(loader, "IndependentHost");
        ClassFile local = host.getInnerClassFiles().stream()
                .filter(c -> "IndependentHost$1Local".equals(c.getThisClassName())).findFirst().orElseThrow();
        assertTrue(local.isLocalNamedStaticType());
        String output = decompile("IndependentHost", loader);
        assertTrue(output, output.contains("class Local"));
        assertTrue(output, output.contains(".size()"));
        compileToZipLoader("IndependentHost", output);
    }

    @Test
    public void testEnclosingTypeParameterUsedInSignatures() throws Exception {
        Loader loader = compileToZipLoader("ScopeHost", """
                import java.util.List;
                public interface ScopeHost<T> {
                    default Object field() {
                        class FieldCapture { List<? extends T[]> value; }
                        return new FieldCapture();
                    }
                    default Object method() {
                        class MethodCapture { <U extends T> U get() { return null; } }
                        return new MethodCapture();
                    }
                    default <M> Object local() {
                        class LocalCapture {
                            int get() { List<M> value = null; return value == null ? 0 : value.size(); }
                        }
                        return new LocalCapture();
                    }
                    default <M> Object independent() {
                        class Independent<M extends Runnable> {
                            List<M> field;
                            <T extends Comparable<T>> T identity(T value) { return value; }
                        }
                        return new Independent<Runnable>();
                    }
                    default Object base() {
                        class BaseCapture extends java.util.ArrayList<T> {}
                        return new BaseCapture();
                    }
                    default Object methodShadow() {
                        class MethodShadow { <T> T get(T value) { return value; } }
                        return new MethodShadow();
                    }
                }
                """);
        ClassFile host = ClassFileDeserializer.deserialize(loader, "ScopeHost");
        for (String name : List.of("FieldCapture", "MethodCapture", "LocalCapture", "BaseCapture")) {
            ClassFile local = host.getInnerClassFiles().stream()
                    .filter(c -> ("ScopeHost$1" + name).equals(c.getThisClassName())).findFirst().orElseThrow();
            assertFalse(name, local.isLocalNamedStaticType());
        }
        for (String name : List.of("Independent", "MethodShadow")) {
            ClassFile local = host.getInnerClassFiles().stream()
                    .filter(c -> ("ScopeHost$1" + name).equals(c.getThisClassName())).findFirst().orElseThrow();
            assertTrue(name, local.isLocalNamedStaticType());
        }
    }

    @Test
    public void testSignatureVariablesRespectTokenBoundariesAndFormalNames() throws Exception {
        Class<?> cf = ClassFile.class;
        Class<?>[] string = {String.class};
        Object variables = invokeHelper(cf, null, "signatureVariables", string,
                "<Empty:U::Ljava/lang/Runnable;V:TT;>Lpkg/TT<+TU;>.Nested<-[TV;>;");
        assertEquals(Set.of("Empty", "U", "V"),
                invokeHelper(variables.getClass(), variables, "declared", new Class<?>[0]));
        assertEquals(Set.of("T", "U", "V"),
                invokeHelper(variables.getClass(), variables, "referenced", new Class<?>[0]));
        variables = invokeHelper(cf, null, "signatureVariables", string, "<T:>()V");
        assertEquals(Set.of("T"), invokeHelper(variables.getClass(), variables, "declared", new Class<?>[0]));
        assertEquals(Set.of(), invokeHelper(variables.getClass(), variables, "referenced", new Class<?>[0]));
    }

    private static byte[] fieldRead(int index) {
        return new byte[] {(byte) Const.GETFIELD, (byte) (index >>> 8), (byte) index};
    }

    @Test
    public void testGenericWriterFallbacks() throws Exception {
        Loader loader = compileToZipLoader("WriterHost", """
                import java.util.*;
                public class WriterHost<T> {
                    static List raw;
                    static List<String> typed;
                    static String text;
                    public static class Nested {}
                    public <U,V> void generic(Object arg) {
                        class Local { U field; }
                        new Local();
                    }
                    public void plain(Object arg) {}
                    public void set(T value) {}
                }
                """);
        ClassFile host = ClassFileDeserializer.deserialize(loader, "WriterHost");
        ClassFile local = ClassFileDeserializer.deserialize(loader, "WriterHost$1Local");
        local.setOuterClass(host);
        ClassFile nested = host.getInnerClassFiles().stream()
                .filter(c -> "WriterHost$Nested".equals(c.getThisClassName())).findFirst().orElseThrow();
        nested.setOuterClass(host);
        var visitor = newVisitorFor(host);
        Class<?> sw = visitor.getClass();
        Class<?>[] string = {String.class};
        assertEquals("Ljava/util/Map;", invokeHelper(sw, visitor, "eraseIfUndeclaredTypeVariable", string,
                "Ljava/util/Map<Ljava/lang/String;Ljava/util/List<+TX;>;>;"));
        assertEquals("Ljava/util/Map<Ljava/lang/String;-TT;>;", invokeHelper(sw, visitor,
                "eraseIfUndeclaredTypeVariable", string, "Ljava/util/Map<Ljava/lang/String;-TT;>;"));
        assertFalse((boolean) invokeHelper(sw, visitor, "isShadowedByMethodTypeParameter", string, "T"));
        assertTrue((boolean) invokeHelper(sw, visitor, "isTypeVariableDeclaredInEnclosingMethod",
                new Class<?>[] {ClassFile.class, String.class}, local, "V"));
        assertFalse((boolean) invokeHelper(sw, visitor, "isTypeVariableDeclaredInEnclosingMethod",
                new Class<?>[] {ClassFile.class, String.class}, local, "X"));
        setHelperField(sw, visitor, "classFile", nested);
        assertFalse((boolean) invokeHelper(sw, visitor, "isTypeVariableInEnclosingTypes",
                new Class<?>[] {String.class, boolean.class}, "T", true));
        assertEquals(List.of(), invokeHelper(sw, visitor, "superTypeArgumentSignatures", string, "java/lang/Object"));
        setHelperField(sw, visitor, "classFile", host);
        setHelperField(sw, visitor, "currentMethod", namedMethod(host, "generic"));
        assertTrue((boolean) invokeHelper(sw, visitor, "isShadowedByMethodTypeParameter", string, "U"));
        assertFalse((boolean) invokeHelper(sw, visitor, "isShadowedByMethodTypeParameter", string, "T"));
        Class<?>[] instruction = {Instruction.class};
        assertEquals("Ljava/lang/Object;", invokeHelper(sw, visitor, "argumentGenericSignature", instruction,
                new ALoad(Const.ALOAD, 0, 1, 1)));
        assertNull(invokeHelper(sw, visitor, "argumentGenericSignature", instruction,
                new ALoad(Const.ALOAD, 0, 1, 9)));
        setHelperField(sw, visitor, "currentMethod", namedMethod(host, "plain"));
        assertFalse((boolean) invokeHelper(sw, visitor, "isShadowedByMethodTypeParameter", string, "U"));
        assertEquals("Ljava/lang/Object;", invokeHelper(sw, visitor, "argumentGenericSignature", instruction,
                new ALoad(Const.ALOAD, 0, 1, 1)));
        assertTrue((boolean) invokeHelper(sw, visitor, "isDeclaredObjectArgument", instruction,
                new ALoad(Const.ALOAD, 0, 1, 1)));

        Class<?> ref = Class.forName(sw.getName() + "$MethodReference");
        var constructor = ref.getDeclaredConstructor(String.class, String.class, String.class);
        constructor.setAccessible(true);
        Object setter = constructor.newInstance("WriterHost", "set", "(Ljava/lang/Object;)V");
        assertNull(invokeHelper(sw, visitor, "uncheckedObjectArgumentCastFor",
                new Class<?>[] {Instruction.class, ref, int.class}, new ALoad(Const.ALOAD, 0, 1, 1), setter, 1));
        assertNull(invokeHelper(sw, visitor, "substitutedReceiverTypeArgument",
                new Class<?>[] {ref, String.class}, setter, "T"));

        var typeMaker = new org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker(loader);
        List<org.jd.core.v1.model.javasyntax.type.TypeParameter> params = new ArrayList<>();
        typeMaker.makeTypeTypes("WriterHost").getTypeParameters().forEach(params::add);
        Class<?>[] match = {List.class, List.class, String.class, boolean.class};
        assertNull(invokeHelper(sw, visitor, "matchReceiverTypeArg", match, params, List.of(), "T", false));
        assertEquals("TT;", invokeHelper(sw, visitor, "matchReceiverTypeArg", match, params, List.of("-TT;"), "T", true));
        assertNull(invokeHelper(sw, visitor, "matchReceiverTypeArg", match, params, List.of("Ljava/lang/String;"), "T", false));
        assertNull(invokeHelper(sw, visitor, "matchReceiverTypeArg", match, params, List.of("TX;"), "T", false));
        assertEquals(List.of(), invokeHelper(sw, null, "extractTopLevelTypeArgs",
                new Class<?>[] {String.class, String.class}, "Ljava/lang/Object;", "Ljava/util/Map<"));
        assertEquals(List.of("Ljava/util/List<TT;>;", "*"), invokeHelper(sw, null, "extractTopLevelTypeArgs",
                new Class<?>[] {String.class, String.class}, "Ljava/util/Map<Ljava/util/List<TT;>;*>;", "Ljava/util/Map<"));

    }

    @Test
    public void testClassFileWriterFallbacks() throws Exception {
        Loader loader = compileToZipLoader("WriterHost", """
                import java.util.List;
                public class WriterHost {
                    static List raw;
                    static List<String> typed;
                    static String text;
                }
                class Dollar$Plain {}
                class Dollar$WithNested { static class Nested {} }
                """);
        ClassFile host = ClassFileDeserializer.deserialize(loader, "WriterHost");
        Class<?> cw = jd.core.process.writer.ClassFileWriter.class;
        var writerCtor = cw.getDeclaredConstructor(Loader.class, jd.core.printer.Printer.class,
                jd.core.model.reference.ReferenceMap.class, List.class);
        writerCtor.setAccessible(true);
        Object writer = writerCtor.newInstance(loader, null, new jd.core.model.reference.ReferenceMap(), List.of());
        Class<?>[] nestedTypes = {ClassFile.class, String.class};
        assertFalse((boolean) invokeHelper(cw, writer, "isProtectedNestedClass", nestedTypes, host, "Dollar$Plain"));
        assertFalse((boolean) invokeHelper(cw, writer, "isProtectedNestedClass", nestedTypes, host, "Dollar$WithNested"));
        Class<?>[] fieldTypes = {ClassFile.class, String.class, String.class, String.class};
        assertEquals("Ljava/util/List<Ljava/lang/String;>;", invokeHelper(cw, writer, "getStaticFieldSignature",
                fieldTypes, host, "WriterHost", "typed", "Ljava/util/List;"));
        assertNull(invokeHelper(cw, writer, "getStaticFieldSignature", fieldTypes, host, "WriterHost", "typed", "I"));
        assertNull(invokeHelper(cw, writer, "getStaticFieldSignature", fieldTypes, host, "missing/Type", "x", "I"));
    }

    @Test
    public void testSingleSubJumpAtBoundary() throws Exception {
        BranchInstruction a = branch(Const.IFEQ, 0, 1, 10);
        BranchInstruction b = branch(Const.IFEQ, 2, 1, 8);
        BranchInstruction c = branch(Const.IFNE, 4, 1, 18);
        BranchInstruction d = branch(Const.IFEQ, 10, 1, 14);
        List<Instruction> branches = new ArrayList<>(List.of(a, b, c, d));
        assertEquals(3, invokeHelper(ComparisonInstructionAnalyzer.class, null, "extractSubJumpBlock",
                new Class<?>[] {List.class, int.class, int.class, boolean.class}, branches, 2, 10, true));
        assertEquals(List.of(a, b, c, d), branches);
        branches = new ArrayList<>(List.of(a, b, c));
        assertEquals(3, invokeHelper(ComparisonInstructionAnalyzer.class, null, "extractSubJumpBlock",
                new Class<?>[] {List.class, int.class, int.class, boolean.class}, branches, 2, 10, true));
        assertEquals(List.of(a, b, c), branches);
        branches = new ArrayList<>(List.of(a, c, d));
        assertEquals(1, invokeHelper(ComparisonInstructionAnalyzer.class, null, "extractSubJumpBlock",
                new Class<?>[] {List.class, int.class, int.class, boolean.class}, branches, 1, 10, true));
        assertEquals(2, branches.size());
        assertEquals(d, branches.get(1));
    }

    @Test
    public void testCastAndRawForEachGuards() throws Exception {
        ClassFile host = compileSingleClass("CastHost", """
                import java.util.*;
                public class CastHost<T> {
                    List<String> field;
                    static List raw;
                    static String text;
                    static List<String> typed;
                    static Object read() { return raw; }
                    static Object readText() { return text; }
                    static Object readTyped() { return typed; }
                    void write(List<String> value, Other other) { field = value; other.field = value; }
                    void loop(String value) {}
                    Class<?> literal() { return String.class; }
                    String string() { return "literal"; }
                    static class Other { List<String> field; }
                }
                """);
        var cp = host.getConstantPool();
        var visitor = newVisitorFor(host);
        Class<?> sw = visitor.getClass();
        var maker = new org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker(host.getLoader());
        Class<?> objectType = org.jd.core.v1.model.javasyntax.type.ObjectType.class;
        Class<?>[] castTypes = {Instruction.class, objectType};
        int stringClass = cp.addConstantClass(cp.addConstantUtf8("java/lang/String"));
        var literal = new jd.core.model.instruction.bytecode.instruction.Ldc(Const.LDC, 0, 1, stringClass);
        var classOfT = maker.makeFromSignature("Ljava/lang/Class<TT;>;");
        assertTrue((boolean) invokeHelper(sw, visitor, "isClassLiteralCastToGenericClass", castTypes, literal, classOfT));
        assertFalse((boolean) invokeHelper(sw, visitor, "isClassLiteralCastToGenericClass", castTypes, literal,
                maker.makeFromSignature("Ljava/util/List<TT;>;")));
        assertFalse((boolean) invokeHelper(sw, visitor, "isClassLiteralCastToGenericClass", castTypes, literal,
                maker.makeFromSignature("[Ljava/lang/Class<TT;>;")));
        assertFalse((boolean) invokeHelper(sw, visitor, "isClassLiteralCastToGenericClass", castTypes, literal,
                maker.makeFromSignature("Ljava/lang/Class<Ljava/lang/String;>;")));
        int literalIndex = -1;
        for (int i = 1; i < cp.size(); i++) {
            if (cp.get(i) instanceof org.apache.bcel.classfile.ConstantString) {
                literalIndex = i;
                break;
            }
        }
        assertTrue(literalIndex > 0);
        var stringLiteral = new jd.core.model.instruction.bytecode.instruction.Ldc(Const.LDC, 0, 1, literalIndex);
        assertFalse((boolean) invokeHelper(sw, visitor, "isClassLiteralCastToGenericClass", castTypes, stringLiteral, classOfT));
        Class<?>[] wildcardTypes = {String.class, Instruction.class};
        assertEquals("Ljava/lang/Class<TT;>;", invokeHelper(sw, visitor, "wildcardToConcreteCastSignature",
                wildcardTypes, "Ljava/lang/Class<TT;>;", literal));
        assertNull(invokeHelper(sw, visitor, "wildcardToConcreteCastSignature", wildcardTypes,
                "Ljava/lang/Class<TT;>;", stringLiteral));
        assertNull(invokeHelper(sw, visitor, "wildcardToConcreteCastSignature", wildcardTypes,
                "Ljava/util/List<TT;>;", literal));
        assertNull(invokeHelper(sw, visitor, "wildcardToConcreteCastSignature", wildcardTypes,
                "[Ljava/lang/Class<TT;>;", literal));
        assertNull(invokeHelper(sw, visitor, "wildcardToConcreteCastSignature", wildcardTypes,
                "Ljava/lang/Class<Ljava/lang/String;>;", literal));

        int own = findFieldRefIndex(host, "CastHost", "field", "Ljava/util/List;");
        int other = findFieldRefIndex(host, "CastHost$Other", "field", "Ljava/util/List;");
        assertTrue(own > 0 && other > 0);
        var recv = new ALoad(Const.ALOAD, 0, 1, 0);
        var arg = new ALoad(Const.ALOAD, 0, 1, 1);
        var listOfT = maker.makeFromSignature("Ljava/util/List<TT;>;");
        assertTrue((boolean) invokeHelper(sw, visitor, "needsUncheckedCast", castTypes,
                new PutField(Const.PUTFIELD, 0, 1, own, recv, arg), listOfT));
        assertFalse((boolean) invokeHelper(sw, visitor, "needsUncheckedCast", castTypes,
                new PutField(Const.PUTFIELD, 0, 1, other, recv, arg), listOfT));
        assertFalse((boolean) invokeHelper(sw, visitor, "needsUncheckedCast", castTypes,
                new PutField(Const.PUTFIELD, 0, 1, own, recv, arg), maker.makeFromSignature("[Ljava/util/List<TT;>;")));

        Class<?> layout = jd.core.process.layouter.JavaSourceLayouter.class;
        var loop = namedMethod(host, "loop");
        var locals = loop.getLocalVariables();
        var unknown = new jd.core.model.instruction.bytecode.instruction.AConstNull(Const.ACONST_NULL, 0, 1);
        var raw = new jd.core.model.instruction.bytecode.instruction.CheckCast(Const.CHECKCAST, 0, 1,
                cp.addConstantClass(cp.addConstantUtf8("java/util/List")), arg);
        var store = new jd.core.model.instruction.bytecode.instruction.AStore(Const.ASTORE, 0, 1, 1, unknown);
        var ffe = new jd.core.model.instruction.fast.instruction.FastForEach(
                jd.core.model.instruction.fast.FastConstants.FOREACH, 0, 1, 20, store, raw, List.of());
        Class<?>[] eachTypes = {ClassFile.class, jd.core.model.classfile.Method.class, ffe.getClass()};
        assertEquals("Ljava/lang/Iterable<Ljava/lang/String;>;", invokeHelper(layout, null,
                "rawForEachCastSignature", eachTypes, host, loop, ffe));
        ffe.setVariable(new jd.core.model.instruction.bytecode.instruction.AStore(Const.ASTORE, 0, 1, 99, unknown));
        assertNull(invokeHelper(layout, null, "rawForEachCastSignature", eachTypes, host, loop, ffe));
        ffe.setVariable(unknown);
        assertNull(invokeHelper(layout, null, "rawForEachCastSignature", eachTypes, host, loop, ffe));
        ffe.setVariable(new ALoad(Const.ALOAD, 0, 1, 99));
        assertNull(invokeHelper(layout, null, "rawForEachCastSignature", eachTypes, host, loop, ffe));
        ffe.setVariable(new IConst(Const.ICONST_1, 0, 1, 1));
        assertNull(invokeHelper(layout, null, "rawForEachCastSignature", eachTypes, host, loop, ffe));
        ffe.setVariable(store);
        ffe.setValues(new jd.core.model.instruction.bytecode.instruction.CheckCast(Const.CHECKCAST, 0, 1, stringClass, arg));
        assertNull(invokeHelper(layout, null, "rawForEachCastSignature", eachTypes, host, loop, ffe));
        ffe.setValues(new jd.core.model.instruction.bytecode.instruction.CheckCast(Const.CHECKCAST, 0, 1,
                cp.addConstantUtf8("Ljava/util/List<Ljava/lang/String;>;"), arg));
        assertNull(invokeHelper(layout, null, "rawForEachCastSignature", eachTypes, host, loop, ffe));
        ffe.setValues(new jd.core.model.instruction.bytecode.instruction.CheckCast(Const.CHECKCAST, 0, 1,
                cp.addConstantUtf8("[Ljava/util/List;"), arg));
        assertNull(invokeHelper(layout, null, "rawForEachCastSignature", eachTypes, host, loop, ffe));
        ffe.setValues(raw);
        loop.setLocalVariables(null);
        try {
            assertNull(invokeHelper(layout, null, "rawForEachCastSignature", eachTypes, host, loop, ffe));
        } finally {
            loop.setLocalVariables(locals);
        }
    }

    @Test
    public void testCastOfParameterizedFactoryResult() throws Exception {
        ClassFile host = compileSingleClass("FactoryHost", """
                import java.util.*;
                public class FactoryHost<T> {
                    interface Factory<R> { R get(); }
                    void use(Factory<List<String>> factory, Factory<List> raw,
                            Factory<List<String>[]> array, Factory<T> generic) {
                        factory.get(); raw.get(); array.get(); generic.get();
                    }
                }
                """);
        var cp = host.getConstantPool();
        var method = namedMethod(host, "use");
        var locals = method.getLocalVariables();
        var visitor = new jd.core.process.analyzer.classfile.visitor.ReplaceRedundantCastVisitor(host, locals, method);
        Class<?> rv = visitor.getClass();
        int callIndex = -1;
        for (int i = 1; i < cp.size(); i++) {
            if (cp.get(i) instanceof org.apache.bcel.classfile.ConstantInterfaceMethodref ref
                    && "FactoryHost$Factory".equals(cp.getConstantClassName(ref.getClassIndex()))) {
                callIndex = i;
                break;
            }
        }
        assertTrue(callIndex > 0);
        int listClass = cp.addConstantClass(cp.addConstantUtf8("java/util/List"));
        int stringClass = cp.addConstantClass(cp.addConstantUtf8("java/lang/String"));
        Class<?>[] types = {jd.core.model.instruction.bytecode.instruction.CheckCast.class,
                jd.core.model.instruction.bytecode.instruction.InvokeNoStaticInstruction.class};
        for (int slot = 1; slot <= 4; slot++) {
            var call = new jd.core.model.instruction.bytecode.instruction.Invokeinterface(
                    Const.INVOKEINTERFACE, 0, 1, callIndex, new ALoad(Const.ALOAD, 0, 1, slot), List.of());
            var cast = new jd.core.model.instruction.bytecode.instruction.CheckCast(Const.CHECKCAST, 0, 1, listClass, call);
            assertEquals(slot == 1, invokeHelper(rv, visitor, "isRawCastOfParameterizedResult", types, cast, call));
            if (slot == 1) {
                var otherCast = new jd.core.model.instruction.bytecode.instruction.CheckCast(Const.CHECKCAST, 0, 1,
                        stringClass, call);
                assertFalse((boolean) invokeHelper(rv, visitor, "isRawCastOfParameterizedResult", types, otherCast, call));
                var loop = new jd.core.model.instruction.fast.instruction.FastForEach(
                        jd.core.model.instruction.fast.FastConstants.FOREACH, 0, 1, 20,
                        new ALoad(Const.ALOAD, 0, 1, 5), cast, List.of());
                assertEquals(call, invokeHelper(rv, visitor, "redundantAssertOrForEachCast",
                        new Class<?>[] {Instruction.class, Instruction.class}, loop, cast));
            }
        }
    }

    private ClassFile compileSingleClass(String name, String source) throws IOException {
        Loader loader = compileToZipLoader(name, source);
        return ClassFileDeserializer.deserialize(loader, name);
    }

    private int findFieldRefIndex(ClassFile cf, String owner, String name, String desc) {
        ConstantPool cp = cf.getConstantPool();
        for (int i = 1; i < cp.size(); i++) {
            Constant c = cp.get(i);
            if (c instanceof ConstantFieldref fr) {
                ConstantClass cc = (ConstantClass) cp.get(fr.getClassIndex());
                ConstantUtf8 className = (ConstantUtf8) cp.get(cc.getNameIndex());
                ConstantNameAndType nat = (ConstantNameAndType) cp.get(fr.getNameAndTypeIndex());
                ConstantUtf8 fn = (ConstantUtf8) cp.get(nat.getNameIndex());
                ConstantUtf8 fd = (ConstantUtf8) cp.get(nat.getSignatureIndex());
                if (owner.equals(className.getBytes()) && name.equals(fn.getBytes()) && desc.equals(fd.getBytes())) {
                    return i;
                }
            }
        }
        return -1;
    }

    @Test
    public void testSourceWriterVisitorRemainingHelpers() throws Exception {
        ClassFile host = compileSwvHost();
        var visitor = newVisitorFor(host);
        Class<?> sw = visitor.getClass();

        assertTrue((boolean) invokeHelper(sw, visitor, "isThisReference",
                new Class<?>[] {Instruction.class}, new ALoad(Const.ALOAD, 0, 1, 0)));
        assertFalse((boolean) invokeHelper(sw, visitor, "isThisReference",
                new Class<?>[] {Instruction.class}, new ALoad(Const.ALOAD, 0, 1, 1)));
        assertTrue((boolean) invokeHelper(sw, visitor, "isThisReference",
                new Class<?>[] {Instruction.class}, new IConst(ByteCodeConstants.OUTERTHIS, 0, 1, 0)));
        setHelperField(sw, visitor, "methodAccessFlags", Const.ACC_STATIC);
        assertFalse((boolean) invokeHelper(sw, visitor, "isThisReference",
                new Class<?>[] {Instruction.class}, new ALoad(Const.ALOAD, 0, 1, 0)));

        setHelperField(sw, visitor, "currentCallReceiver", new ALoad(Const.ALOAD, 0, 1, 1));
        assertNull(invokeHelper(sw, visitor, "resolveReceiverSignature",
                new Class<?>[] {boolean[].class}, (Object) new boolean[1]));

        assertFalse((boolean) invokeHelper(sw, visitor, "hasClassTypeParameters",
                new Class<?>[] {String.class}, "java/lang/Object"));
        assertTrue((boolean) invokeHelper(sw, visitor, "hasClassTypeParameters",
                new Class<?>[] {String.class}, "SwvHost"));

        ClassFile cfRef = compileSingleClass("OtherFieldRef",
                "public class OtherFieldRef { int f() { return java.util.Collections.EMPTY_LIST.size(); } }");
        int extIdx = findFieldRefIndex(cfRef, "java/util/Collections", "EMPTY_LIST", "Ljava/util/List;");
        assertTrue(extIdx > 0);
        var refVisitor = newVisitorFor(cfRef);
        assertFalse((boolean) invokeHelper(sw, refVisitor, "isOwnFieldWithDifferentTypeArgs",
                new Class<?>[] {int.class, org.jd.core.v1.model.javasyntax.type.ObjectType.class}, extIdx, null));

        Class<?> baseArg = org.jd.core.v1.model.javasyntax.type.BaseTypeArgument.class;
        var declared = new org.jd.core.v1.model.javasyntax.type.GenericType("T");
        var undeclared = new org.jd.core.v1.model.javasyntax.type.GenericType("MISSING");
        var listArgs = new org.jd.core.v1.model.javasyntax.type.TypeArguments();
        listArgs.add(declared);
        listArgs.add(undeclared);
        assertFalse((boolean) invokeHelper(sw, visitor, "hasUndeclaredTypeVariable", new Class<?>[] {baseArg}, declared));
        assertTrue((boolean) invokeHelper(sw, visitor, "hasUndeclaredTypeVariable", new Class<?>[] {baseArg},
                new org.jd.core.v1.model.javasyntax.type.WildcardExtendsTypeArgument(undeclared)));
        assertTrue((boolean) invokeHelper(sw, visitor, "hasUndeclaredTypeVariable", new Class<?>[] {baseArg},
                new org.jd.core.v1.model.javasyntax.type.WildcardSuperTypeArgument(undeclared)));
        assertTrue((boolean) invokeHelper(sw, visitor, "hasUndeclaredTypeVariable", new Class<?>[] {baseArg}, listArgs));

        assertTrue((boolean) invokeHelper(sw, null, "hasTypeVariable", new Class<?>[] {baseArg}, declared));
        assertTrue((boolean) invokeHelper(sw, null, "hasTypeVariable", new Class<?>[] {baseArg},
                new org.jd.core.v1.model.javasyntax.type.WildcardExtendsTypeArgument(declared)));
        assertTrue((boolean) invokeHelper(sw, null, "hasTypeVariable", new Class<?>[] {baseArg},
                new org.jd.core.v1.model.javasyntax.type.WildcardSuperTypeArgument(declared)));
        assertTrue((boolean) invokeHelper(sw, null, "hasTypeVariable", new Class<?>[] {baseArg}, listArgs));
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
