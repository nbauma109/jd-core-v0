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
        Method hasFieldSig = ClassFile.class.getDeclaredMethod("hasAnyFieldGenericSignature");
        hasFieldSig.setAccessible(true);
        Method hasMethodSig = ClassFile.class.getDeclaredMethod("hasAnyMethodGenericSignature");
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
            assertFalse((boolean) hasFieldSig.invoke(cf));
            assertFalse((boolean) hasMethodSig.invoke(cf));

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

    private Loader compileToZipLoader(String className, String source) throws IOException {
        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve(className + ".java");
        Files.writeString(src, source, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        int rc = compiler.run(null, null, null, "-g", "-d", dir.toString(), src.toString());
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
