/**
 * Copyright (C) 2007-2019 Emmanuel Dupuy GPLv3
 * Copyright (C) 2026 Nicolas Baumann (GitHub: nbauma109), with Claude Sonnet 5 (claude-sonnet-5) and Claude Sonnet 5.5 (claude-sonnet-5-5)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package jd.core.process.writer.visitor;

import org.apache.bcel.Const;
import org.apache.bcel.classfile.Constant;
import org.apache.bcel.classfile.ConstantCP;
import org.apache.bcel.classfile.ConstantClass;
import org.apache.bcel.classfile.ConstantFieldref;
import org.apache.bcel.classfile.ConstantNameAndType;
import org.apache.bcel.classfile.ConstantUtf8;
import org.apache.bcel.classfile.Signature;
import org.jd.core.v1.api.loader.Loader;
import org.jd.core.v1.model.javasyntax.type.AbstractTypeArgumentVisitor;
import org.jd.core.v1.model.javasyntax.type.BaseType;
import org.jd.core.v1.model.javasyntax.type.BaseTypeArgument;
import org.jd.core.v1.model.javasyntax.type.BaseTypeParameter;
import org.jd.core.v1.model.javasyntax.type.GenericType;
import org.jd.core.v1.model.javasyntax.type.InnerObjectType;
import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.model.javasyntax.type.Type;
import org.jd.core.v1.model.javasyntax.type.TypeArgument;
import org.jd.core.v1.model.javasyntax.type.TypeParameter;
import org.jd.core.v1.model.javasyntax.type.TypeParameterWithTypeBounds;
import org.jd.core.v1.model.javasyntax.type.TypeArgumentVisitable;
import org.jd.core.v1.model.javasyntax.type.TypeArguments;
import org.jd.core.v1.model.javasyntax.type.TypeVisitor;
import org.jd.core.v1.model.javasyntax.type.Types;
import org.jd.core.v1.model.javasyntax.type.WildcardExtendsTypeArgument;
import org.jd.core.v1.model.javasyntax.type.WildcardSuperTypeArgument;
import org.jd.core.v1.model.javasyntax.type.WildcardTypeArgument;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker.MethodTypes;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker.TypeTypes;
import org.jd.core.v1.util.StringConstants;

import java.util.regex.Pattern;
import java.util.regex.Matcher;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

import jd.core.model.classfile.ClassFile;
import jd.core.model.classfile.ConstantPool;
import jd.core.model.classfile.Field;
import jd.core.model.classfile.LocalVariable;
import jd.core.model.classfile.LocalVariables;
import jd.core.model.classfile.Method;
import jd.core.model.instruction.bytecode.ByteCodeConstants;
import jd.core.model.instruction.bytecode.instruction.ALoad;
import jd.core.model.instruction.bytecode.instruction.ANewArray;
import jd.core.model.instruction.bytecode.instruction.AThrow;
import jd.core.model.instruction.bytecode.instruction.ArrayLength;
import jd.core.model.instruction.bytecode.instruction.ArrayLoadInstruction;
import jd.core.model.instruction.bytecode.instruction.ArrayReference;
import jd.core.model.instruction.bytecode.instruction.ArrayStoreInstruction;
import jd.core.model.instruction.bytecode.instruction.AssertInstruction;
import jd.core.model.instruction.bytecode.instruction.AssignmentInstruction;
import jd.core.model.instruction.bytecode.instruction.BinaryOperatorInstruction;
import jd.core.model.instruction.bytecode.instruction.CheckCast;
import jd.core.model.instruction.bytecode.instruction.ComplexConditionalBranchInstruction;
import jd.core.model.instruction.bytecode.instruction.ConstInstruction;
import jd.core.model.instruction.bytecode.instruction.ConstructorReference;
import jd.core.model.instruction.bytecode.instruction.ConvertInstruction;
import jd.core.model.instruction.bytecode.instruction.DupLoad;
import jd.core.model.instruction.bytecode.instruction.DupStore;
import jd.core.model.instruction.bytecode.instruction.ExceptionLoad;
import jd.core.model.instruction.bytecode.instruction.GetField;
import jd.core.model.instruction.bytecode.instruction.GetStatic;
import jd.core.model.instruction.bytecode.instruction.Goto;
import jd.core.model.instruction.bytecode.instruction.IConst;
import jd.core.model.instruction.bytecode.instruction.IInc;
import jd.core.model.instruction.bytecode.instruction.IfCmp;
import jd.core.model.instruction.bytecode.instruction.IfInstruction;
import jd.core.model.instruction.bytecode.instruction.IncInstruction;
import jd.core.model.instruction.bytecode.instruction.IndexInstruction;
import jd.core.model.instruction.bytecode.instruction.InitArrayInstruction;
import jd.core.model.instruction.bytecode.instruction.InstanceOf;
import jd.core.model.instruction.bytecode.instruction.AConstNull;
import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.bytecode.instruction.InvokeInstruction;
import jd.core.model.instruction.bytecode.instruction.InvokeNew;
import jd.core.model.instruction.bytecode.instruction.InvokeNoStaticInstruction;
import jd.core.model.instruction.bytecode.instruction.Invokespecial;
import jd.core.model.instruction.bytecode.instruction.Invokestatic;
import jd.core.model.instruction.bytecode.instruction.Invokevirtual;
import jd.core.model.instruction.bytecode.instruction.Jsr;
import jd.core.model.instruction.bytecode.instruction.LoadInstruction;
import jd.core.model.instruction.bytecode.instruction.MultiANewArray;
import jd.core.model.instruction.bytecode.instruction.NewArray;
import jd.core.model.instruction.bytecode.instruction.Pop;
import jd.core.model.instruction.bytecode.instruction.PutField;
import jd.core.model.instruction.bytecode.instruction.PutStatic;
import jd.core.model.instruction.bytecode.instruction.ReturnInstruction;
import jd.core.model.instruction.bytecode.instruction.StaticMethodReference;
import jd.core.model.instruction.bytecode.instruction.StoreInstruction;
import jd.core.model.instruction.bytecode.instruction.TernaryOpStore;
import jd.core.model.instruction.bytecode.instruction.TernaryOperator;
import jd.core.model.instruction.bytecode.instruction.UnaryOperatorInstruction;
import jd.core.model.instruction.fast.FastConstants;
import jd.core.model.instruction.fast.instruction.FastDeclaration;
import jd.core.model.instruction.fast.instruction.FastInstruction;
import jd.core.model.instruction.fast.instruction.FastSwitch;
import jd.core.model.reference.ReferenceMap;
import jd.core.printer.InstructionPrinter;
import jd.core.process.deserializer.ClassFileDeserializer;
import jd.core.process.layouter.visitor.MinLineNumberVisitor;
import jd.core.process.writer.ConstantValueWriter;
import jd.core.process.writer.EnumSwitchNameResolver;
import jd.core.process.writer.EnumSwitchNameResolver.EnumSwitchNames;
import jd.core.process.writer.PatternSwitchLabelWriter;
import jd.core.process.writer.SignatureWriter;
import jd.core.process.analyzer.instruction.fast.visitor.CheckLocalVariableUsedVisitor;
import jd.core.util.SignatureUtil;
import jd.core.util.StringUtil;
import jd.core.util.UtilConstants;

public class SourceWriterVisitor extends AbstractTypeArgumentVisitor implements TypeVisitor
{
    private static final String[] CMP_NAMES = {
            "==", "<", ">", "", "!", "<=", ">=", "!=" };
    private static final char[] BIN_OPS = {'&', '^', '|'};
    private static final String OBJECT_SIGNATURE = "Ljava/lang/Object;";
    private static final String CLASS_SIGNATURE = "Ljava/lang/Class;";

    private final Loader loader;
    private final InstructionPrinter printer;
    private final ReferenceMap referenceMap;
    private final Set<String> keywordSet;
    private ConstantPool constants;
    private LocalVariables localVariables;

    private ClassFile classFile;
    private int methodAccessFlags;
    private Method currentMethod;
    /** Generic signature of the type that the method returns, or null if the method has no generic signature */
    private String returnSignature;
    /** The values of the returned conditional operator which are cast to the returned type. */
    private final Set<Instruction> uncheckedCastBranches = Collections.newSetFromMap(new IdentityHashMap<>());
    /** A type variable of a generic signature: the names of the parameters and of the classes do not follow these */
    private static final Pattern TYPE_VARIABLE_IN_SIGNATURE = Pattern.compile("(?<=[<;:+\\-\\[*])T([^;<>:.]+);");
    /** Set while writing the {@code new} expression of a cast to a type variable, where {@code <>} cannot be inferred. */
    private boolean suppressDiamond;
    /** The field whose initializer is being written, or null outside field initializers. */
    private ClassFile currentFieldClassFile;
    private Field currentField;
    /** Explicit type arguments for chained zero-arg static factory calls whose target type cannot be inferred backwards. */
    private final Map<Invokestatic, String> explicitFactoryTypeArguments = new IdentityHashMap<>();
    /** Receiver expression of the non-static invocation whose arguments are currently being written. */
    private Instruction currentCallReceiver;

    public void setCurrentField(ClassFile currentFieldClassFile, Field currentField)
    {
        this.currentFieldClassFile = currentFieldClassFile;
        this.currentField = currentField;
        this.explicitFactoryTypeArguments.clear();
    }
    private int firstOffset;
    private int lastOffset;
    private int previousOffset;
    private final TypeMaker typeMaker;

    private java.util.List<Instruction> fastNodes;

    public SourceWriterVisitor(
        Loader loader,
        InstructionPrinter printer,
        ReferenceMap referenceMap,
        Set<String> keywordSet)
    {
        this.loader = loader;
        this.printer = printer;
        this.referenceMap = referenceMap;
        this.keywordSet = keywordSet;
        this.typeMaker = new TypeMaker(loader);
    }

    /*
     * Affichage de toutes les instructions avec
     *  - firstOffset <= offset
     *  - offset <= lastOffset.
     */
    /** Writes the name of a type, as the other references to it in the source are written (qualified, nested...) */
    public void writeTypeName(String internalTypeName)
    {
        String className = SignatureWriter.internalClassNameToClassName(
            this.loader, this.referenceMap, this.classFile, internalTypeName);
        this.printer.printType(internalTypeName, className, this.classFile.getThisClassName());
    }

    public ClassFile getClassFile() {
        return this.classFile;
    }

    public LocalVariables getLocalVariables() {
        return this.localVariables;
    }

    public void init(
        ClassFile classFile, Method method, int firstOffset, int lastOffset)
    {
        this.classFile = classFile;
        this.firstOffset = firstOffset;
        this.lastOffset = lastOffset;
        this.previousOffset = 0;

        if (classFile == null || method == null)
        {
            this.constants = null;
            this.methodAccessFlags = 0;
            this.localVariables = null;
        }
        else
        {
            this.constants = classFile.getConstantPool();
            this.methodAccessFlags = method.getAccessFlags();
            this.localVariables = method.getLocalVariables();
        }
        this.currentMethod = method;
        this.fastNodes = method == null ? null : method.getFastNodes();
        this.returnSignature = genericReturnSignature(method);
    }

    private static String genericReturnSignature(Method method)
    {
        Signature signature = method == null ? null : method.getAttributeSignature();
        if (signature == null) {
            return null;
        }
        String methodSignature = signature.getSignature();
        int end = methodSignature.indexOf('^', methodSignature.lastIndexOf(')'));
        return methodSignature.substring(methodSignature.lastIndexOf(')') + 1, end == -1 ? methodSignature.length() : end);
    }

    public int visit(Instruction instruction)
    {
        int lineNumber = MinLineNumberVisitor.visit(instruction);

        if (instruction.getOffset() < this.firstOffset ||
            this.previousOffset > this.lastOffset) {
            return lineNumber;
        }

        switch (instruction.getOpcode())
        {
        case Const.ARRAYLENGTH:
            {
                lineNumber = visit(instruction, ((ArrayLength)instruction).getArrayref());

                if (this.firstOffset <= this.previousOffset &&
                    instruction.getOffset() <= this.lastOffset)
                {
                    this.printer.print(lineNumber, '.');
                    this.printer.printJavaWord("length");
                }
            }
            break;
        case ByteCodeConstants.ARRAYLOAD:
            {
                ArrayLoadInstruction ali = (ArrayLoadInstruction)instruction;
                lineNumber = writeArray(ali, ali.getArrayref(), ali.getIndexref());
            }
            break;
        case Const.AASTORE,
             ByteCodeConstants.ARRAYSTORE:
            {
                ArrayStoreInstruction asi = (ArrayStoreInstruction)instruction;
                lineNumber = writeArray(asi, asi.getArrayref(), asi.getIndexref());

                int nextOffset = this.previousOffset + 1;
                if (this.firstOffset <= nextOffset &&
                    nextOffset <= this.lastOffset) {
                    this.printer.print(lineNumber, " = ");
                    String valueCastSig = arrayStoreCastSignature(asi);
                    if (valueCastSig != null) {
                        this.printer.print(lineNumber, '(');
                        SignatureWriter.writeSignature(
                                this.loader, this.printer, this.referenceMap, this.classFile, valueCastSig);
                        this.printer.print(lineNumber, ')');
                    }
                }

                lineNumber = visit(asi, asi.getValueref());
            }
            break;
        case Const.ANEWARRAY:
            {
                ANewArray newArray = (ANewArray)instruction;
                Instruction dimension = newArray.getDimension();

                String signature = constants.getConstantClassName(newArray.getIndex());

                if (signature.charAt(0) != '[') {
                    signature = SignatureUtil.createTypeName(signature);
                }

                String signatureWithoutArray =
                    SignatureUtil.cutArrayDimensionPrefix(signature);

                int nextOffset = this.previousOffset + 1;

                if (this.firstOffset <= this.previousOffset &&
                    nextOffset <= this.lastOffset)
                {
                    this.printer.printKeyword(lineNumber, "new");
                    this.printer.print(' ');

                    SignatureWriter.writeSignature(
                        this.loader, this.printer, this.referenceMap,
                        this.classFile, signatureWithoutArray);

                    this.printer.print(lineNumber, '[');
                }

                lineNumber = visit(dimension);

                if (this.firstOffset <= this.previousOffset &&
                    instruction.getOffset() <= this.lastOffset)
                {
                    this.printer.print(lineNumber, ']');

                    int dimensionCount =
                        signature.length() - signatureWithoutArray.length();

                    for (int i=dimensionCount; i>0; --i) {
                        this.printer.print(lineNumber, "[]");
                    }
                }
            }
            break;
        case Const.ACONST_NULL:
            {
                if (this.firstOffset <= this.previousOffset &&
                    instruction.getOffset() <= this.lastOffset) {
                    this.printer.printKeyword(lineNumber, "null");
                }
            }
            break;
        case ByteCodeConstants.ASSERT:
            {
                AssertInstruction ai = (AssertInstruction)instruction;

                int nextOffset = this.previousOffset + 1;

                if (this.firstOffset <= this.previousOffset &&
                    nextOffset <= this.lastOffset)
                {
                    this.printer.printKeyword(lineNumber, "assert");
                    this.printer.print(' ');
                }

                lineNumber = visit(ai, ai.getTest());

                if (ai.getMsg() != null)
                {

                    if (this.firstOffset <= this.previousOffset &&
                        ai.getMsg().getOffset() <= this.lastOffset) {
                        this.printer.print(lineNumber, " : ");
                    }

                    lineNumber = visit(ai, ai.getMsg());
                }
            }
            break;
        case ByteCodeConstants.ASSIGNMENT:
            lineNumber = writeAssignmentInstruction(
                (AssignmentInstruction)instruction);
            if (instruction.getNext() != null) {
                this.printer.print(", ");
                lineNumber = visit(instruction.getNext());
            }
            break;
        case Const.ATHROW:
            {
                AThrow athrow = (AThrow)instruction;
                int nextOffset = this.previousOffset + 1;

                if (this.firstOffset <= this.previousOffset &&
                    nextOffset <= this.lastOffset)
                {
                    this.printer.printKeyword(lineNumber, "throw");
                    this.printer.print(' ');
                }

                lineNumber = visit(athrow.getValueref());
            }
            break;
        case ByteCodeConstants.UNARYOP:
            {
                UnaryOperatorInstruction ioi =
                    (UnaryOperatorInstruction)instruction;

                int nextOffset = this.previousOffset + 1;

                if (this.firstOffset <= this.previousOffset &&
                    nextOffset <= this.lastOffset) {
                    this.printer.print(lineNumber, ioi.getOperator());
                }

                lineNumber = visit(ioi, ioi.getValue());
            }
            break;
        case ByteCodeConstants.BINARYOP:
            lineNumber = writeBinaryOperatorInstruction(
                (BinaryOperatorInstruction)instruction);
            break;
        case Const.BIPUSH,
             Const.SIPUSH,
             ByteCodeConstants.ICONST:
            lineNumber = writeBIPushSIPushIConst((IConst)instruction);
            break;
        case ByteCodeConstants.LCONST:
            if (this.firstOffset <= this.previousOffset &&
                instruction.getOffset() <= this.lastOffset)
            {
                this.printer.printNumeric(lineNumber,
                    String.valueOf(((ConstInstruction)instruction).getValue()) + 'L');
            }
            break;
        case ByteCodeConstants.FCONST:
            if (this.firstOffset <= this.previousOffset &&
                instruction.getOffset() <= this.lastOffset)
            {
                String value =
                    String.valueOf(((ConstInstruction)instruction).getValue());
                if (value.indexOf('.') == -1) {
                    value += ".0";
                }
                this.printer.printNumeric(lineNumber, value + 'F');
            }
            break;
        case ByteCodeConstants.DCONST:
            if (this.firstOffset <= this.previousOffset &&
                instruction.getOffset() <= this.lastOffset)
            {
                String value =
                    String.valueOf(((ConstInstruction)instruction).getValue());
                if (value.indexOf('.') == -1) {
                    value += ".0";
                }
                this.printer.printNumeric(lineNumber, value + 'D');
            }
            break;
        case ByteCodeConstants.CONVERT:
            lineNumber = writeConvertInstruction(
                (ConvertInstruction)instruction);
            break;
        case ByteCodeConstants.IMPLICITCONVERT:
            lineNumber = visit(((ConvertInstruction)instruction).getValue());
            break;
        case Const.CHECKCAST:
            {
                CheckCast checkCast = (CheckCast)instruction;

                int nextOffset = this.previousOffset + 1;

                if (this.firstOffset <= this.previousOffset &&
                    nextOffset <= this.lastOffset)
                {
                    this.printer.print(lineNumber, '(');

                    String signature = checkCast.getReturnedSignature(classFile, localVariables);

                    SignatureWriter.writeSignature(
                        this.loader, this.printer, this.referenceMap,
                        this.classFile, signature);

                    this.printer.print(')');
                }

                boolean previousSuppressDiamond = this.suppressDiamond;
                this.suppressDiamond = checkCast.getObjectref() instanceof InvokeNew
                        && typeMaker.makeFromSignature(checkCast.getReturnedSignature(classFile, localVariables)) instanceof GenericType;
                try {
                    lineNumber = visit(checkCast, checkCast.getObjectref());
                } finally {
                    this.suppressDiamond = previousSuppressDiamond;
                }
            }
            break;
        case FastConstants.DECLARE:
            lineNumber = writeDeclaration((FastDeclaration)instruction);
            break;
        case FastConstants.SWITCH,
             FastConstants.SWITCH_ENUM,
             FastConstants.SWITCH_STRING:
            lineNumber = writeSwitchExpression((FastSwitch)instruction);
            break;
        case ByteCodeConstants.DUPSTORE:
            {
                DupStore dupStore = (DupStore)instruction;

                int nextOffset = this.previousOffset + 1;

                if (this.firstOffset <= this.previousOffset &&
                    nextOffset <= this.lastOffset)
                {
                    this.printer.print(
                        lineNumber, StringConstants.TMP_LOCAL_VARIABLE_NAME);
                    this.printer.print(instruction.getOffset());
                    this.printer.print('_');
                    this.printer.print(
                        ((DupStore)instruction).getObjectref().getOffset());
                    this.printer.print(" = ");
                }

                lineNumber = visit(instruction, dupStore.getObjectref());
            }
            break;
        case ByteCodeConstants.DUPLOAD:
            {
                int nextOffset = this.previousOffset + 1;

                if (this.firstOffset <= this.previousOffset &&
                    nextOffset <= this.lastOffset)
                {
                    this.printer.print(
                        lineNumber, StringConstants.TMP_LOCAL_VARIABLE_NAME);
                    this.printer.print(instruction.getOffset());
                    this.printer.print('_');
                    this.printer.print(
                        ((DupLoad)instruction).getDupStore().getObjectref().getOffset());
                }
            }
            break;
        case FastConstants.ENUMVALUE:
            lineNumber = writeEnumValueInstruction((InvokeNew)instruction);
            break;
        case Const.GETFIELD:
            writeGetField((GetField)instruction);
            break;
        case Const.GETSTATIC:
            lineNumber = writeGetStatic((GetStatic)instruction);
            break;
        case ByteCodeConstants.OUTERTHIS:
            lineNumber = writeOuterThis((GetStatic)instruction);
            break;
        case Const.GOTO:
            {
                if (this.firstOffset <= this.previousOffset &&
                    instruction.getOffset() <= this.lastOffset)
                {
                    Goto gotoInstruction = (Goto)instruction;
                    this.printer.printKeyword(lineNumber, "goto");
                    this.printer.print(' ');
                    this.printer.print(
                        lineNumber, gotoInstruction.getJumpOffset());
                }
            }
            break;
        case FastConstants.GOTO_CONTINUE:
            if (this.firstOffset <= this.previousOffset &&
                instruction.getOffset() <= this.lastOffset)
            {
                this.printer.printKeyword(lineNumber, "continue");
            }
            break;
        case FastConstants.GOTO_BREAK:
            if (this.firstOffset <= this.previousOffset &&
                instruction.getOffset() <= this.lastOffset)
            {
                this.printer.printKeyword(lineNumber, "break");
            }
            break;
        case ByteCodeConstants.IF:
            lineNumber = writeIfTest((IfInstruction)instruction);
            break;
        case ByteCodeConstants.IFCMP:
            lineNumber = writeIfCmpTest((IfCmp)instruction);
            break;
        case ByteCodeConstants.IFXNULL:
            lineNumber = writeIfXNullTest((IfInstruction)instruction);
            break;
        case ByteCodeConstants.COMPLEXIF:
            lineNumber = writeComplexConditionalBranchInstructionTest(
                (ComplexConditionalBranchInstruction)instruction);
            break;
        case Const.IINC:
            lineNumber = writeIInc((IInc)instruction);
            if (instruction.getNext() != null) {
                this.printer.print(", ");
                lineNumber = visit(instruction.getNext());
            }
            break;
        case ByteCodeConstants.PREINC:
            lineNumber = writePreInc((IncInstruction)instruction);
            break;
        case ByteCodeConstants.POSTINC:
            lineNumber = writePostInc((IncInstruction)instruction);
            if (instruction.getNext() != null) {
                this.printer.print(", ");
                lineNumber = visit(instruction.getNext());
            }
            break;
        case ByteCodeConstants.INVOKENEW:
            lineNumber = writeInvokeNewInstruction((InvokeNew)instruction);
            break;
        case Const.INSTANCEOF:
            {
                InstanceOf instanceOf = (InstanceOf)instruction;

                lineNumber = visit(instanceOf, instanceOf.getObjectref());

                if (this.firstOffset <= this.previousOffset &&
                    instruction.getOffset() <= this.lastOffset)
                {
                    this.printer.print(lineNumber, ' ');
                    this.printer.printKeyword("instanceof");
                    this.printer.print(' ');

                    // reference to a class, array, or interface
                    String signature =
                        constants.getConstantClassName(instanceOf.getIndex());

                    if (signature.charAt(0) != '[') {
                        signature = SignatureUtil.createTypeName(signature);
                    }

                    if (instanceOf.getPatternVariable() != null) {
                        // The pattern declares the variable: it keeps its type arguments
                        String bound = instanceOf.getPatternVariable().getSignature(constants);
                        if (bound != null && bound.indexOf('<') != -1 && bound.startsWith(signature.substring(0, signature.length() - 1) + "<")) {
                            signature = bound;
                        }
                    }

                    SignatureWriter.writeSignature(
                        this.loader, this.printer, this.referenceMap,
                        this.classFile, signature);

                    if (instanceOf.getRecordPatternVariables() != null)
                    {
                        writeRecordPattern(instanceOf.getRecordPatternVariables());
                    }

                    if (instanceOf.getPatternVariable() != null)
                    {
                        this.printer.print(' ');
                        this.printer.print(lineNumber,
                            constants.getConstantUtf8(instanceOf.getPatternVariable().getNameIndex()));
                    }
                }
            }
            break;
        case Const.INVOKEINTERFACE,
             Const.INVOKEVIRTUAL:
            lineNumber = writeInvokeNoStaticInstruction(
                (InvokeNoStaticInstruction)instruction);
            break;
        case Const.INVOKESPECIAL:
            lineNumber = writeInvokespecial(
                (InvokeNoStaticInstruction)instruction);
            break;
        case Const.INVOKESTATIC:
            lineNumber = writeInvokestatic((Invokestatic)instruction);
            break;
        case Const.JSR:
            {
                if (this.firstOffset <= this.previousOffset &&
                    instruction.getOffset() <= this.lastOffset)
                {
                    this.printer.printKeyword(lineNumber, "jsr");
                    this.printer.print(' ');
                    this.printer.print((short)((Jsr)instruction).getBranch());
                }
            }
            break;
        case Const.LDC,
             Const.LDC2_W:
            lineNumber = writeLcdInstruction((IndexInstruction)instruction);
            break;
        case ByteCodeConstants.LOAD,
             Const.ALOAD,
             Const.ILOAD:
            lineNumber = writeLoadInstruction((LoadInstruction)instruction);
            break;
        case Const.MULTIANEWARRAY:
            lineNumber = writeMultiANewArray((MultiANewArray)instruction);
            break;
        case Const.NEW:
            {
                if (this.firstOffset <= this.previousOffset &&
                    instruction.getOffset() <= this.lastOffset)
                {
                    this.printer.printKeyword(lineNumber, "new");
                    this.printer.print(' ');
                    this.printer.print(
                        lineNumber, constants.getConstantClassName(
                            ((IndexInstruction)instruction).getIndex()));
                }
            }
            break;
        case Const.NEWARRAY:
            {
                NewArray newArray = (NewArray)instruction;
                int nextOffset = this.previousOffset + 1;

                if (this.firstOffset <= this.previousOffset &&
                    nextOffset <= this.lastOffset)
                {
                    this.printer.printKeyword(lineNumber, "new");
                    this.printer.print(' ');
                    SignatureWriter.writeSignature(
                        this.loader, this.printer,
                        this.referenceMap, this.classFile,
                        SignatureUtil.getSignatureFromType(newArray.getType()));
                    this.printer.print(lineNumber, '[');
                }

                lineNumber = visit(newArray.getDimension());

                if (this.firstOffset <= this.previousOffset &&
                    instruction.getOffset() <= this.lastOffset) {
                    this.printer.print(lineNumber, ']');
                }
            }
            break;
        case Const.POP:
            lineNumber = writeDiscardedValue((Pop)instruction);
            break;
        case Const.PUTFIELD:
            {
                PutField putField = (PutField)instruction;

                ConstantFieldref cfr = constants.getConstantFieldref(putField.getIndex());
                ConstantNameAndType cnat =
                    constants.getConstantNameAndType(cfr.getNameAndTypeIndex());

                boolean displayPrefix = false;

                if (this.localVariables.containsLocalVariableWithNameIndex(cnat.getNameIndex()))
                {
                    if (putField.getObjectref().getOpcode() == Const.ALOAD) {
                        if (((ALoad)putField.getObjectref()).getIndex() == 0) {
                            displayPrefix = true;
                        }
                    } else if (putField.getObjectref().getOpcode() == ByteCodeConstants.OUTERTHIS && !needAPrefixForThisField(
                            cnat.getNameIndex(), cnat.getSignatureIndex(),
                            (GetStatic)putField.getObjectref())) {
                        displayPrefix = true;
                    }
                }

                if (this.firstOffset <= this.previousOffset &&
                    putField.getObjectref().getOffset() <= this.lastOffset)
                {
                    if (!displayPrefix)
                    {
                        this.printer.addNewLinesAndPrefix(lineNumber);
                        this.printer.startOfOptionalPrefix();
                    }

                    lineNumber = visit(putField, putField.getObjectref());
                    this.printer.print(lineNumber, '.');

                    if (!displayPrefix)
                    {
                        this.printer.endOfOptionalPrefix();
                    }
                }

                String fieldName =
                    constants.getConstantUtf8(cnat.getNameIndex());
                if (this.keywordSet.contains(fieldName)) {
                    fieldName = StringConstants.JD_FIELD_PREFIX + fieldName;
                }

                int nextOffset = this.previousOffset + 1;

                if (this.firstOffset <= this.previousOffset &&
                    nextOffset <= this.lastOffset)
                {
                    String internalClassName =
                        this.constants.getConstantClassName(cfr.getClassIndex());
                    String descriptor =
                        this.constants.getConstantUtf8(cnat.getSignatureIndex());
                    this.printer.printField(
                        lineNumber, internalClassName, fieldName,
                        descriptor, this.classFile.getThisClassName());
                    this.printer.print(" = ");
                    if (cfr.getClassIndex() == classFile.getThisClassIndex()
                            && isThisReference(putField.getObjectref())) {
                        String fieldSig = ownFieldSignature(fieldName, descriptor);
                        String castSig = wildcardToConcreteCastSignature(fieldSig, putField.getValueref());
                        if (castSig == null && fieldSig != null && fieldSig.startsWith("T")
                                && fieldSig.endsWith(";")
                                && !isShadowedByMethodTypeParameter(fieldSig.substring(1, fieldSig.length() - 1))
                                && hasRawReceiverOrErasedObject(putField.getValueref())) {
                            castSig = fieldSig;
                        }
                        if (castSig == null && fieldSig != null && fieldSig.startsWith("[T")
                                && putField.getValueref() instanceof TernaryOperator ternary
                                && (isObjectArrayCast(ternary.getValue1()) || isObjectArrayCast(ternary.getValue2()))) {
                            this.printer.print(lineNumber, '(');
                            SignatureWriter.writeSignature(
                                    this.loader, this.printer, this.referenceMap, this.classFile, fieldSig);
                            this.printer.print(lineNumber, ")(");
                            lineNumber = visit(putField.getValueref());
                            this.printer.print(lineNumber, ')');
                            break;
                        }
                        if (castSig != null) {
                            this.printer.print(lineNumber, '(');
                            SignatureWriter.writeSignature(
                                    this.loader, this.printer, this.referenceMap, this.classFile, castSig);
                            this.printer.print(lineNumber, ')');
                        }
                    }
                }

                lineNumber = visit(putField.getValueref());
            }
            break;
        case Const.PUTSTATIC:
            lineNumber = writePutStatic((PutStatic)instruction);
            break;
        case Const.RET:
            {
                if (this.firstOffset <= this.previousOffset &&
                    instruction.getOffset() <= this.lastOffset)
                {
                    this.printer.startOfError();
                    this.printer.printKeyword(lineNumber, "ret");
                    this.printer.endOfError();
                }
            }
            break;
        case Const.RETURN:
            {
                if (this.firstOffset <= this.previousOffset &&
                    instruction.getOffset() <= this.lastOffset) {
                    this.printer.printKeyword(lineNumber, "return");
                }
            }
            break;
        case ByteCodeConstants.XRETURN:
            {
                ReturnInstruction ri = (ReturnInstruction)instruction;

                boolean inLambda = this.printer.toString().endsWith(" -> ");
                boolean startsThisPart = !inLambda && !ri.isKeywordPrinted();
                if (startsThisPart) {
                    this.printer.printKeyword(ri.getLineNumber(), "return");
                    this.printer.print(' ');
                }
                // (the body of a lambda which has a lambda in it is written in several parts: the keyword is not written
                // in the parts which follow the first one, in an expression lambda either)
                ri.setKeywordPrinted(true);

                // (the body of a lambda of the returned call splits it: the type is written with the first part only)
                boolean wrapAssignment = false;
                if ((startsThisPart || inLambda) && requiresRawReceiverReturnCast(ri)) {
                    String castSig = this.returnSignature != null && (this.returnSignature.startsWith("[T") || this.returnSignature.startsWith("T"))
                            ? this.returnSignature : ri.getReturnedSignature(classFile, localVariables);
                    this.printer.print(ri.getLineNumber(), '(');
                    SignatureWriter.writeSignature(
                            this.loader, this.printer, this.referenceMap, this.classFile, castSig);
                    this.printer.print(ri.getLineNumber(), ')');
                }
                else if (startsThisPart && requiresUncheckedReturnCast(ri)) {
                    this.printer.print(ri.getLineNumber(), '(');
                    SignatureWriter.writeSignature(
                            this.loader, this.printer, this.referenceMap, this.classFile, this.returnSignature);
                    this.printer.print(ri.getLineNumber(), ')');
                    wrapAssignment = ri.getValueref() instanceof PutField
                            || ri.getValueref() instanceof AssignmentInstruction;
                }

                if (startsThisPart) {
                    markUncheckedCastBranches(ri.getValueref());
                }
                if (wrapAssignment) {
                    this.printer.print(ri.getLineNumber(), '(');
                }
                lineNumber = visit(ri.getValueref());
                if (wrapAssignment) {
                    this.printer.print(lineNumber, ')');
                }
            }
            break;
        case ByteCodeConstants.STORE,
            Const.ASTORE,
            Const.ISTORE:
                lineNumber = writeStoreInstruction((StoreInstruction) instruction);
                if (instruction.getNext() !=  null) {
                    this.printer.print(", ");
                    lineNumber = visit(instruction.getNext());
                }
            break;
        case ByteCodeConstants.EXCEPTIONLOAD:
            lineNumber = writeExceptionLoad((ExceptionLoad)instruction);
            break;
        case ByteCodeConstants.RETURNADDRESSLOAD:
            {
                if (this.firstOffset <= this.previousOffset &&
                    instruction.getOffset() <= this.lastOffset)
                {
                    this.printer.startOfError();
                    this.printer.printKeyword(lineNumber, "returnAddress");
                    this.printer.endOfError();
                }
            }
            break;
        case ByteCodeConstants.TERNARYOPSTORE:
            {
                int nextOffset = this.previousOffset + 1;

                if (this.firstOffset <= this.previousOffset &&
                    nextOffset <= this.lastOffset)
                {
                    this.printer.startOfError();
                    this.printer.print(lineNumber, "tmpTernaryOp");
                    this.printer.print(lineNumber, " = ");
                    this.printer.endOfError();
                }

                lineNumber = visit(
                    instruction, ((TernaryOpStore)instruction).getObjectref());
            }
            break;
        case ByteCodeConstants.TERNARYOP:
            {
                TernaryOperator tp = (TernaryOperator)instruction;

                lineNumber = visit(tp.getTest());

                int nextOffset = this.previousOffset + 1;

                if (this.firstOffset <= this.previousOffset &&
                    nextOffset <= this.lastOffset) {
                    this.printer.print(lineNumber, " ? ");
                }

                if (this.firstOffset <= this.previousOffset && nextOffset <= this.lastOffset
                        && areDifferentNumericWrappers(tp.getValue1(), tp.getValue2())) {
                    // 'b ? Double.valueOf(s) : Long.valueOf(s)' is a double: the byte code merges the two references
                    this.printer.print(lineNumber, "(Number)");
                }

                lineNumber = visitBranchOfTernary(tp, tp.getValue1(), lineNumber);

                nextOffset = this.previousOffset + 1;

                if (this.firstOffset <= this.previousOffset &&
                    nextOffset <= this.lastOffset) {
                    this.printer.print(lineNumber, " : ");
                }

                lineNumber = visitBranchOfTernary(tp, tp.getValue2(), lineNumber);
            }
            break;
        case ByteCodeConstants.INITARRAY:
            lineNumber = writeInitArrayInstruction(
                (InitArrayInstruction)instruction);
            break;
        case ByteCodeConstants.NEWANDINITARRAY:
            lineNumber = writeNewAndInitArrayInstruction(
                (InitArrayInstruction)instruction);
            break;
        case Const.NOP:
            break;
        case Const.INVOKEDYNAMIC:
            // (a method reference which a later part of the instructions writes, with the arguments after a lambda,
            // is not written before the lambda)
            if (this.firstOffset <= this.previousOffset
                    && (this.previousOffset + 1 <= this.lastOffset || this.lastOffset == 0)) {
                writeInvokeDynamic(instruction);
            }
            break;
        default:
            System.err.println(
                    "Can not write code for " +
                    instruction.getClass().getName() +
                    ", opcode=" + instruction.getOpcode());
        }

        this.previousOffset = instruction.getOffset();

        return lineNumber;
    }

    /**
     * The compiler does not keep the cast of a value to a parameterization of its own class ({@code (Predicate<T>) FALSE},
     * {@code (List<E>) new ArrayList<>(causes)}): without it the value does not have the type that the method returns.
     */
    private boolean requiresUncheckedReturnCast(ReturnInstruction instruction)
    {
        ObjectType returnedType = returnedTypeWithArguments();
        return returnedType != null && !(instruction.getValueref() instanceof TernaryOperator)
                && needsUncheckedCast(instruction.getValueref(), returnedType);
    }

    private String ownFieldSignature(String name, String descriptor)
    {
        for (Field field : classFile.getFields()) {
            if (name.equals(constants.getConstantUtf8(field.getNameIndex()))
                    && descriptor.equals(constants.getConstantUtf8(field.getDescriptorIndex()))) {
                return field.getSignature(constants);
            }
        }
        return null;
    }

    private Type ownFieldType(String name, String descriptor)
    {
        String signature = ownFieldSignature(name, descriptor);
        return signature == null ? null : typeMaker.makeFromSignature(signature);
    }

    /** @return the type which the method returns, if it has type arguments, null otherwise */
    private ObjectType returnedTypeWithArguments()
    {
        if (this.returnSignature == null || this.returnSignature.indexOf('<') == -1) {
            return null;
        }
        Type returned = typeMaker.makeFromSignature(this.returnSignature);
        return returned instanceof ObjectType returnedType && returnedType.getTypeArguments() != null ? returnedType : null;
    }

    /** The branches of a conditional operator which is returned are cast one by one: {@code c ? null : (Class<T>) x.get()}. */
    private void markUncheckedCastBranches(Instruction value)
    {
        if (value instanceof TernaryOperator ternary) {
            markUncheckedCastBranches(ternary.getValue1());
            markUncheckedCastBranches(ternary.getValue2());
            return;
        }
        ObjectType returnedType = returnedTypeWithArguments();
        if (returnedType != null && needsUncheckedCast(value, returnedType)) {
            uncheckedCastBranches.add(value);
            return;
        }
        if (this.returnSignature != null && this.returnSignature.startsWith("T")
                && value.getOpcode() != Const.ACONST_NULL
                && !(value instanceof CheckCast)
                && hasRawReceiverOrErasedObject(value)) {
            uncheckedCastBranches.add(value);
        }
    }

    private boolean isObjectArrayCast(Instruction value)
    {
        return value instanceof CheckCast cc
                && "[Ljava/lang/Object;".equals(cc.getReturnedSignature(classFile, localVariables));
    }

    private boolean hasRawReceiverOrErasedObject(Instruction value)
    {
        if (value instanceof InvokeNoStaticInstruction invocation
                && invocation.getObjectref() instanceof CheckCast checkCast) {
            String receiverSignature = checkCast.getReturnedSignature(classFile, localVariables);
            if (receiverSignature != null && receiverSignature.indexOf('<') == -1) {
                return true;
            }
        }
        return OBJECT_SIGNATURE.equals(value.getReturnedSignature(classFile, localVariables));
    }

    private String arrayStoreCastSignature(ArrayStoreInstruction asi)
    {
        if (asi.getValueref().getOpcode() == Const.ACONST_NULL || asi.getValueref() instanceof CheckCast) {
            return null;
        }
        if (asi.getArrayref() instanceof GetField gf && !isThisReference(gf.getObjectref())) {
            return null;
        }
        String arraySig = asi.getArrayref().getReturnedSignature(classFile, localVariables);
        String valSig = asi.getValueref().getReturnedSignature(classFile, localVariables);
        if (arraySig != null && arraySig.startsWith("[T") && valSig != null
                && isReferenceSignature(valSig) && !valSig.equals(arraySig.substring(1))) {
            String elemSig = arraySig.substring(1);
            if (asi.getArrayref() instanceof GetField && elemSig.endsWith(";")
                    && isShadowedByMethodTypeParameter(elemSig.substring(1, elemSig.length() - 1))) {
                return null;
            }
            return elemSig;
        }
        return null;
    }

    private boolean needsUncheckedCast(Instruction value, ObjectType returnedType)
    {
        if (isClassLiteralCastToGenericClass(value, returnedType)) {
            return true;
        }
        if (value instanceof AssignmentInstruction ai && ai.getValue1() instanceof GetField gf) {
            return isOwnFieldWithDifferentTypeArgs(gf.getIndex(), returnedType);
        }
        if (value instanceof PutField putField) {
            return isOwnFieldWithDifferentTypeArgs(putField.getIndex(), returnedType);
        }
        if (value instanceof GetStatic || value instanceof GetField) {
            return isAnyFieldWithDifferentTypeArgs(((IndexInstruction) value).getIndex(), returnedType);
        }
        if (!(value instanceof InvokeNew creation)) {
            return returnsWildcardOfReturnedClass(value, returnedType);
        }
        // A diamond infers the type arguments from the one which the argument has, with a wildcard
        if (creation.getArgs().size() != 1 || !hasTypeVariable(returnedType.getTypeArguments())) {
            return false;
        }
        TypeTypes created = typeMaker.makeTypeTypes(
                constants.getConstantClassName(constants.getConstantMethodref(creation.getIndex()).getClassIndex()));
        if (this.classFile.getMajorVersion() < Const.MAJOR_1_7 || created == null || created.getTypeParameters() == null) {
            // (no diamond is written)
            return false;
        }
        String argument = creation.getArgs().get(0).getReturnedSignature(classFile, localVariables);
        int wildcard = argument == null ? -1 : argument.indexOf("<+");
        if (wildcard == -1 || argument.lastIndexOf('>') < wildcard + 2) {
            return false;
        }
        // The elements are inferred as the type argument of the target, unless it is another type: new UnmodifiableSet<>(Set<? extends E>) is a Set<E>
        String bound = argument.substring(wildcard + 2, argument.lastIndexOf('>'));
        return !this.returnSignature.contains(bound);
    }

    /**
     * {@code (Class<T>) cls.getComponentType()}: the call returns a {@code Class<?>}, and {@code (Stream<E>) of(stream).filter(p)}:
     * a wildcard of the receiver is the type argument of the result. The compiler does not keep such a cast.
     */
    private boolean returnsWildcardOfReturnedClass(Instruction value, ObjectType returnedType)
    {
        if (!(value instanceof InvokeInstruction call)) {
            return false;
        }
        MethodTypes types = methodTypesOf(call);
        if (types == null || !(types.getReturnedType() instanceof ObjectType declared)
                || !declared.getInternalName().equals(returnedType.getInternalName())
                || declared.getDimension() != returnedType.getDimension()) {
            return false;
        }
        if (hasWildcard(declared.getTypeArguments())) {
            return !declared.getTypeArguments().equals(returnedType.getTypeArguments());
        }
        if (call instanceof InvokeNoStaticInstruction withReceiver && withReceiver.getObjectref() instanceof InvokeInstruction receiver) {
            MethodTypes receiverTypes = methodTypesOf(receiver);
            if (receiverTypes != null && receiverTypes.getReturnedType() instanceof ObjectType received
                    && hasWildcard(received.getTypeArguments()) && !hasWildcard(returnedType.getTypeArguments())) {
                return true;
            }
            if (!hasWildcard(returnedType.getTypeArguments()) && hasWildcardArgument(receiver)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasWildcardArgument(InvokeInstruction call)
    {
        for (Instruction argument : call.getArgs()) {
            String signature = argument.getReturnedSignature(classFile, localVariables);
            if (signature != null && signature.indexOf('<') != -1
                    && typeMaker.makeFromSignature(signature) instanceof ObjectType argumentType
                    && hasWildcard(argumentType.getTypeArguments())) {
                return true;
            }
        }
        return false;
    }

    private MethodTypes methodTypesOf(InvokeInstruction call)
    {
        ConstantCP methodref = constants.getConstantMethodref(call.getIndex());
        ConstantNameAndType nameAndType = constants.getConstantNameAndType(methodref.getNameAndTypeIndex());
        return typeMaker.makeMethodTypes(constants.getConstantClassName(methodref.getClassIndex()),
                constants.getConstantUtf8(nameAndType.getNameIndex()), constants.getConstantUtf8(nameAndType.getSignatureIndex()));
    }

    private static boolean hasWildcard(BaseTypeArgument arguments)
    {
        if (arguments instanceof WildcardTypeArgument || arguments instanceof WildcardExtendsTypeArgument
                || arguments instanceof WildcardSuperTypeArgument) {
            return true;
        }
        if (arguments instanceof TypeArguments list) {
            for (TypeArgument argument : list) {
                if (hasWildcard(argument)) {
                    return true;
                }
            }
        }
        return false;
    }

    private String eraseIfUndeclaredTypeVariable(String signature)
    {
        if (signature == null || signature.indexOf('<') == -1 || !signature.endsWith(";")) {
            return signature;
        }
        if (this.currentMethod != null && this.currentMethod.isLambda(this.constants)) {
            return signature;
        }
        Type parsed = typeMaker.makeFromSignature(signature);
        if (parsed instanceof ObjectType ot && ot.getTypeArguments() != null
                && hasUndeclaredTypeVariable(ot.getTypeArguments())) {
            return signature.substring(0, signature.indexOf('<')) + ';';
        }
        return signature;
    }

    private boolean hasUndeclaredTypeVariable(BaseTypeArgument arguments)
    {
        if (arguments instanceof GenericType gt) {
            return !isTypeVariableDeclared(gt.getName());
        }
        if (arguments instanceof WildcardExtendsTypeArgument wildcard) {
            return hasUndeclaredTypeVariable(wildcard.type());
        }
        if (arguments instanceof WildcardSuperTypeArgument wildcard) {
            return hasUndeclaredTypeVariable(wildcard.type());
        }
        if (arguments instanceof ObjectType ot && ot.getTypeArguments() != null) {
            return hasUndeclaredTypeVariable(ot.getTypeArguments());
        }
        if (arguments instanceof TypeArguments list) {
            for (TypeArgument arg : list) {
                if (hasUndeclaredTypeVariable(arg)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isClassLiteralCastToGenericClass(Instruction value, ObjectType returnedType)
    {
        return value.getOpcode() == Const.LDC
                && "java/lang/Class".equals(returnedType.getInternalName())
                && returnedType.getDimension() == 0
                && hasTypeVariable(returnedType.getTypeArguments())
                && CLASS_SIGNATURE.equals(value.getReturnedSignature(classFile, localVariables));
    }

    private boolean isOwnFieldWithDifferentTypeArgs(int fieldrefIndex, ObjectType returnedType)
    {
        ConstantFieldref fieldref = constants.getConstantFieldref(fieldrefIndex);
        if (fieldref.getClassIndex() != classFile.getThisClassIndex()) {
            return false;
        }
        return isAnyFieldWithDifferentTypeArgs(fieldrefIndex, returnedType);
    }

    private boolean isAnyFieldWithDifferentTypeArgs(int fieldrefIndex, ObjectType returnedType)
    {
        ConstantFieldref fieldref = constants.getConstantFieldref(fieldrefIndex);
        ConstantNameAndType nameAndType = constants.getConstantNameAndType(fieldref.getNameAndTypeIndex());
        String ownerName = constants.getConstantClassName(fieldref.getClassIndex());
        String fieldName = constants.getConstantUtf8(nameAndType.getNameIndex());
        String fieldDescriptor = constants.getConstantUtf8(nameAndType.getSignatureIndex());
        Type field = fieldref.getClassIndex() == classFile.getThisClassIndex()
                ? ownFieldType(fieldName, fieldDescriptor)
                : typeMaker.makeFieldType(ownerName, fieldName, fieldDescriptor);
        return field instanceof ObjectType fieldType
                && fieldType.getDimension() == returnedType.getDimension()
                && fieldType.getInternalName().equals(returnedType.getInternalName())
                && fieldType.getTypeArguments() != null
                && !fieldType.getTypeArguments().equals(returnedType.getTypeArguments());
    }

    private boolean isTypeVariableDeclared(String name)
    {
        return isTypeVariableInCurrentMethod(name) || isTypeVariableInEnclosingTypes(name, true);
    }

    private boolean isTypeVariableInCurrentMethod(String name)
    {
        if (this.currentMethod == null) {
            return false;
        }
        MethodTypes mt = typeMaker.makeMethodTypes(
                this.classFile.getThisClassName(),
                this.currentMethod.getName(this.constants),
                this.currentMethod.getDescriptor(this.constants));
        return hasTypeParameterNamed(mt == null ? null : mt.getTypeParameters(), name);
    }

    private boolean isTypeVariableInEnclosingTypes(String name, boolean includeStatic)
    {
        if (!includeStatic && (this.methodAccessFlags & Const.ACC_STATIC) != 0) {
            return false;
        }
        for (ClassFile cf = this.classFile; cf != null; cf = cf.getOuterClass()) {
            TypeTypes tt = typeMaker.makeTypeTypes(cf.getThisClassName());
            if (hasTypeParameterNamed(tt == null ? null : tt.getTypeParameters(), name)
                    || isTypeVariableDeclaredInEnclosingMethod(cf, name)) {
                return true;
            }
            if ((cf.getAccessFlags() & Const.ACC_STATIC) != 0) {
                break;
            }
        }
        return false;
    }

    private static boolean hasTypeParameterNamed(BaseTypeParameter params, String name)
    {
        if (params == null) {
            return false;
        }
        for (TypeParameter tp : params) {
            if (name.equals(tp.getIdentifier())) {
                return true;
            }
        }
        return false;
    }

    private boolean isTypeVariableDeclaredInEnclosingMethod(ClassFile cf, String name)
    {
        ClassFile outer = cf.getOuterClass();
        org.apache.bcel.classfile.EnclosingMethod enclosing = findEnclosingMethod(cf);
        if (outer == null || enclosing == null || enclosing.getEnclosingMethodIndex() == 0) {
            return false;
        }
        ConstantPool cfCp = cf.getConstantPool();
        ConstantNameAndType nat = cfCp.getConstantNameAndType(enclosing.getEnclosingMethodIndex());
        MethodTypes mt = typeMaker.makeMethodTypes(
                outer.getThisClassName(),
                cfCp.getConstantUtf8(nat.getNameIndex()),
                cfCp.getConstantUtf8(nat.getSignatureIndex()));
        if (mt != null && mt.getTypeParameters() != null) {
            for (TypeParameter tp : mt.getTypeParameters()) {
                if (name.equals(tp.getIdentifier())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static org.apache.bcel.classfile.EnclosingMethod findEnclosingMethod(ClassFile cf)
    {
        for (org.apache.bcel.classfile.Attribute attribute : cf.getAttributes()) {
            if (attribute instanceof org.apache.bcel.classfile.EnclosingMethod enclosing) {
                return enclosing;
            }
        }
        return null;
    }

    private static boolean hasTypeVariable(BaseTypeArgument arguments)
    {
        if (arguments instanceof GenericType) {
            return true;
        }
        if (arguments instanceof WildcardExtendsTypeArgument wildcard) {
            return hasTypeVariable(wildcard.type());
        }
        if (arguments instanceof WildcardSuperTypeArgument wildcard) {
            return hasTypeVariable(wildcard.type());
        }
        if (arguments instanceof ObjectType objectType) {
            return objectType.getTypeArguments() != null && hasTypeVariable(objectType.getTypeArguments());
        }
        if (arguments instanceof TypeArguments list) {
            for (TypeArgument argument : list) {
                if (hasTypeVariable(argument)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean requiresRawReceiverReturnCast(ReturnInstruction instruction)
    {
        Instruction value = instruction.getValueref();
        if (this.returnSignature != null && this.returnSignature.startsWith("[T")
                && !(value instanceof CheckCast)
                && value instanceof InvokeNoStaticInstruction inv) {
            String valSig = value.getReturnedSignature(classFile, localVariables);
            if ("[Ljava/lang/Object;".equals(valSig) || isRawStaticFieldCall(inv)) {
                return true;
            }
        }
        if (this.returnSignature != null && this.returnSignature.startsWith("T")
                && !(value instanceof CheckCast)
                && "Ljava/util/Collection;".equals(value.getReturnedSignature(classFile, localVariables))) {
            return true;
        }
        String signature = instruction.getReturnedSignature(classFile, localVariables);
        if (signature == null || signature.charAt(0) != 'T'
                || !(value instanceof InvokeNoStaticInstruction invocation)
                || !(invocation.getObjectref() instanceof CheckCast checkCast)) {
            return false;
        }
        String receiverSignature = checkCast.getReturnedSignature(classFile, localVariables);
        return receiverSignature != null && receiverSignature.indexOf('<') == -1;
    }

    private boolean isRawStaticFieldCall(InvokeNoStaticInstruction inv)
    {
        if (!(inv.getObjectref() instanceof GetStatic gs)) {
            return false;
        }
        ConstantFieldref fieldref = constants.getConstantFieldref(gs.getIndex());
        ConstantNameAndType nameAndType = constants.getConstantNameAndType(fieldref.getNameAndTypeIndex());
        String ownerName = constants.getConstantClassName(fieldref.getClassIndex());
        String fieldName = constants.getConstantUtf8(nameAndType.getNameIndex());
        String fieldDescriptor = constants.getConstantUtf8(nameAndType.getSignatureIndex());
        Type field = fieldref.getClassIndex() == classFile.getThisClassIndex()
                ? ownFieldType(fieldName, fieldDescriptor)
                : typeMaker.makeFieldType(ownerName, fieldName, fieldDescriptor);
        return field instanceof ObjectType fieldType && fieldType.getTypeArguments() == null
                && hasClassTypeParameters(fieldType.getInternalName());
    }

    private boolean hasClassTypeParameters(String internalName)
    {
        TypeTypes tt = typeMaker.makeTypeTypes(internalName);
        return tt != null && tt.getTypeParameters() != null;
    }

    private int visitBranchOfTernary(TernaryOperator ternary, Instruction branch, int lineNumber)
    {
        int nextOffset = this.previousOffset + 1;
        if (uncheckedCastBranches.contains(branch) && this.firstOffset <= this.previousOffset && nextOffset <= this.lastOffset) {
            this.printer.print(lineNumber, '(');
            SignatureWriter.writeSignature(
                    this.loader, this.printer, this.referenceMap, this.classFile, this.returnSignature);
            this.printer.print(lineNumber, ')');
        }
        return visit(ternary, branch);
    }

    protected int visit(Instruction parent, Instruction child)
    {
        return visit(parent.getPriority(), child, false);
    }

    protected int visit(int parentPriority, Instruction child)
    {
        return visit(parentPriority, child, false);
    }

    protected int visit(Instruction parent, Instruction child, boolean alwaysWithParenthesis)
    {
        return visit(parent.getPriority(), child, alwaysWithParenthesis);
    }

    protected int visit(int parentPriority, Instruction child, boolean alwaysWithParenthesis)
    {
        if (parentPriority >= child.getPriority()) {
            return visit(child);
        }
        // (the parentheses of a group which an earlier part of the instructions has written are not written again)
        int nextOffset = this.previousOffset + 1;
        if (this.firstOffset <= this.previousOffset &&
            (nextOffset <= this.lastOffset || alwaysWithParenthesis)) {
            this.printer.print(MinLineNumberVisitor.visit(child), '(');
        }
        int lineNumber = visit(child);
        nextOffset = this.previousOffset + 1;
        if (this.firstOffset <= this.previousOffset &&
            (nextOffset <= this.lastOffset || alwaysWithParenthesis)) {
            this.printer.print(lineNumber, ')');
        }
        return lineNumber;
    }

    private boolean needAPrefixForThisField(
        int fieldNameIndex, int fieldDescriptorIndex, GetStatic getStatic)
    {
        if (this.classFile.getField(fieldNameIndex, fieldDescriptorIndex) != null)
        {
            // La classe courante contient un champ ayant le même nom et la
            // même signature
            return true;
        }

        ConstantFieldref cfr =
            this.constants.getConstantFieldref(getStatic.getIndex());
        String getStaticOuterClassName =
            this.constants.getConstantClassName(cfr.getClassIndex());
        String fieldName = this.constants.getConstantUtf8(fieldNameIndex);
        String fieldDescriptor =
            this.constants.getConstantUtf8(fieldDescriptorIndex);

        ClassFile outerClassFile = this.classFile.getOuterClass();

        String outerClassName;
        while (outerClassFile != null)
        {
            outerClassName = outerClassFile.getThisClassName();
            if (outerClassName.equals(getStaticOuterClassName)) {
                break;
            }

            if (outerClassFile.getField(fieldName, fieldDescriptor) != null)
            {
                // La classe englobante courante contient un champ ayant le
                // même nom et la même signature
                return true;
            }

            outerClassFile = outerClassFile.getOuterClass();
        }

        return false;
    }

    private int writeBIPushSIPushIConst(IConst iconst)
    {
        int lineNumber = iconst.getLineNumber();

        if (this.firstOffset <= this.previousOffset &&
            iconst.getOffset() <= this.lastOffset)
        {
            int value = iconst.getValue();
            String signature = iconst.getSignature();

            switch (signature)
            {
                case "S":
                    if ((short)value == Short.MIN_VALUE)
                    {
                        writeBIPushSIPushIConst(
                            lineNumber, StringConstants.JAVA_LANG_SHORT, StringConstants.MIN_VALUE, "S");
                    }
                    else if ((short)value == Short.MAX_VALUE)
                    {
                        writeBIPushSIPushIConst(
                            lineNumber, StringConstants.JAVA_LANG_SHORT, StringConstants.MAX_VALUE, "S");
                    }
                    else
                    {
                        this.printer.printNumeric(lineNumber, String.valueOf(value));
                    }
                    break;
                case "B":
                    if (value == Byte.MIN_VALUE)
                    {
                        writeBIPushSIPushIConst(
                            lineNumber, StringConstants.JAVA_LANG_BYTE, StringConstants.MIN_VALUE, "B");
                    }
                    else if (value == Byte.MAX_VALUE)
                    {
                        writeBIPushSIPushIConst(
                            lineNumber, StringConstants.JAVA_LANG_BYTE, StringConstants.MAX_VALUE, "B");
                    }
                    else
                    {
                        this.printer.printNumeric(lineNumber, String.valueOf(value));
                    }
                    break;
                case "C":
                    String escapedString =
                        StringUtil.escapeCharAndAppendApostrophe((char)value);
                    String scopeInternalName =  this.classFile.getThisClassName();
                    this.printer.printString(
                        lineNumber, escapedString, scopeInternalName);
                    break;
                case "Z":
                    this.printer.printKeyword(
                        lineNumber, value == 0 ? "false" : "true");
                    break;
                default:
                    this.printer.printNumeric(lineNumber, String.valueOf(value));
            }
        }

        return lineNumber;
    }

    private void writeBIPushSIPushIConst(
        int lineNumber, String internalTypeName, String name, String descriptor)
    {
        String className = SignatureWriter.internalClassNameToClassName(
            this.loader, this.referenceMap, this.classFile, internalTypeName);
        String scopeInternalName = this.classFile.getThisClassName();
        this.printer.printType(
            lineNumber, internalTypeName, className, scopeInternalName);
        this.printer.print(lineNumber, '.');
        this.printer.printStaticField(
            lineNumber, internalTypeName, name, descriptor, scopeInternalName);
    }

    private int writeArray(
        Instruction parent, Instruction arrayref, Instruction indexref)
    {
        int lineNumber = visit(parent, arrayref);

        int nextOffset = this.previousOffset + 1;

        if (this.firstOffset <= this.previousOffset &&
            nextOffset <= this.lastOffset) {
            this.printer.print(lineNumber, '[');
        }

        lineNumber = visit(parent, indexref);

        if (this.firstOffset <= this.previousOffset &&
            parent.getOffset() <= this.lastOffset) {
            this.printer.print(lineNumber, ']');
        }

        return lineNumber;
    }

    /** +, -, *, /, %, <<, >>, >>>, &, |, ^. */
    private int writeBinaryOperatorInstruction(BinaryOperatorInstruction boi)
    {
        int lineNumber;

        String op = boi.getOperator();
        if (op.length() == 1 && Arrays.binarySearch(BIN_OPS, op.charAt(0)) >= 0)
        {
            // Binary operators
            lineNumber =
                writeBinaryOperatorParameterInHexaOrBoolean(boi, boi.getValue1());

            int nextOffset = this.previousOffset + 1;

            if (this.firstOffset <= this.previousOffset &&
                nextOffset <= this.lastOffset)
            {
                this.printer.print(lineNumber, ' ');
                this.printer.print(lineNumber, op);
                this.printer.print(lineNumber, ' ');
            }

            return
                writeBinaryOperatorParameterInHexaOrBoolean(boi, boi.getValue2());
        }

        // Other operators
        boolean castWritten = writeWideningCastIfNeeded(boi);
        lineNumber = castWritten ? visit(2, boi.getValue1(), false) : visit(boi, boi.getValue1());

        int nextOffset = this.previousOffset + 1;

        if (this.firstOffset <= this.previousOffset &&
            nextOffset <= this.lastOffset)
        {
            this.printer.print(lineNumber, ' ');
            this.printer.print(lineNumber, op);
            this.printer.print(lineNumber, ' ');
        }

        if (boi.getPriority() > boi.getValue2().getPriority()) {
            return visit(boi.getValue2());
        }
        if (this.firstOffset <= this.previousOffset &&
            nextOffset <= this.lastOffset) {
            this.printer.print(lineNumber, '(');
        }
        lineNumber = visit(boi.getValue2());
        if (this.firstOffset <= this.previousOffset &&
            boi.getOffset() <= this.lastOffset) {
            this.printer.print(lineNumber, ')');
        }
        return lineNumber;
    }

    protected int writeBinaryOperatorParameterInHexaOrBoolean(
        Instruction parent, Instruction child)
    {
        return writeBinaryOperatorParameterInHexaOrBoolean(parent.getPriority(), child);
    }

    protected int writeBinaryOperatorParameterInHexaOrBoolean(
        int parentPriority, Instruction child)
    {
        if (parentPriority >= child.getPriority()) {
            return writeBinaryOperatorParameterInHexaOrBoolean(child);
        }
        int nextOffset = this.previousOffset + 1;
        if (this.firstOffset <= this.previousOffset &&
            nextOffset <= this.lastOffset) {
            this.printer.print(MinLineNumberVisitor.visit(child), '(');
        }
        int lineNumber = writeBinaryOperatorParameterInHexaOrBoolean(child);
        nextOffset = this.previousOffset + 1;
        if (this.firstOffset <= this.previousOffset &&
            nextOffset <= this.lastOffset) {
            this.printer.print(lineNumber, ')');
        }
        return lineNumber;
    }

    private boolean writeWideningCastIfNeeded(BinaryOperatorInstruction boi)
    {
        if (needsWideningCastForBinaryOperator(boi)
                && this.firstOffset <= this.previousOffset
                && boi.getValue1().getOffset() <= this.lastOffset) {
            writePrimitiveCast(boi.getValue1().getLineNumber(), ((ConvertInstruction) boi.getValue1()).getSignature());
            return true;
        }
        return false;
    }

    private static boolean needsWideningCastForBinaryOperator(BinaryOperatorInstruction boi)
    {
        String op = boi.getOperator();
        if (("<<".equals(op) || ">>".equals(op) || ">>>".equals(op))
                && boi.getValue1().getOpcode() == ByteCodeConstants.IMPLICITCONVERT
                && "J".equals(((ConvertInstruction) boi.getValue1()).getSignature())) {
            return true;
        }
        if (!("/".equals(op) || "%".equals(op) || "*".equals(op) || "+".equals(op) || "-".equals(op))) {
            return false;
        }
        if (boi.getValue1().getOpcode() != ByteCodeConstants.IMPLICITCONVERT
                || boi.getValue2().getOpcode() != ByteCodeConstants.IMPLICITCONVERT) {
            return false;
        }
        String sig1 = ((ConvertInstruction) boi.getValue1()).getSignature();
        String sig2 = ((ConvertInstruction) boi.getValue2()).getSignature();
        return sig1 != null && sig1.equals(sig2) && ("D".equals(sig1) || "F".equals(sig1) || "J".equals(sig1));
    }

    private void writePrimitiveCast(int lineNumber, String signature)
    {
        String keyword = switch (signature) {
            case "D" -> "double";
            case "F" -> "float";
            default -> "long";
        };
        this.printer.print(lineNumber, '(');
        this.printer.printKeyword(keyword);
        this.printer.print(')');
    }

    private int writeBinaryOperatorParameterInHexaOrBoolean(Instruction value)
    {
        int lineNumber = value.getLineNumber();

        if (this.firstOffset <= this.previousOffset &&
            value.getOffset() <= this.lastOffset)
        {
            switch (value.getOpcode())
            {
            case Const.BIPUSH,
                 ByteCodeConstants.ICONST,
                 Const.SIPUSH:
                {
                    IConst iconst = (IConst)value;
                    if ("Z".equals(iconst.getSignature()))
                    {
                        if (iconst.getValue() == 0) {
                            this.printer.printKeyword(lineNumber, "false");
                        } else {
                            this.printer.printKeyword(lineNumber, "true");
                        }
                    }
                    else
                    {
                        this.printer.printNumeric(
                            lineNumber,
                            "0x" + Integer.toHexString(iconst.getValue()).toUpperCase());
                    }
                }
                break;
            case Const.LDC,
                 Const.LDC2_W:
                this.printer.addNewLinesAndPrefix(lineNumber);
                Constant cst = constants.get( ((IndexInstruction)value).getIndex() );
                ConstantValueWriter.writeHexa(
                    this.loader, this.printer, this.referenceMap,
                    this.classFile, cst);
                break;
            default:
                lineNumber = visit(value);
                break;
            }
        }

        return lineNumber;
    }

    protected int writeIfTest(IfInstruction ifInstruction)
    {
        Instruction value = ifInstruction.getValue();
        String signature = value.getReturnedSignature(classFile, localVariables);

        if (signature != null && signature.charAt(0) == 'Z')
        {
            if (ifInstruction.getCmp() == ByteCodeConstants.CMP_EQ
             || ifInstruction.getCmp() == ByteCodeConstants.CMP_LE
             || ifInstruction.getCmp() == ByteCodeConstants.CMP_GE) {
                int nextOffset = this.previousOffset + 1;

                if (this.firstOffset <= this.previousOffset &&
                    nextOffset <= this.lastOffset) {
                    this.printer.print(ifInstruction.getLineNumber(), "!");
                }
            }

            return visit(2, value);

//            visit(ifInstruction, ifInstruction.value);
//            switch (ifInstruction.cmp)
//            {
//            case ByteCodeConstants.CMP_EQ:
//            case ByteCodeConstants.CMP_LE:
//            case ByteCodeConstants.CMP_GE:
//                spw.print(" == false");
//                break;
//            default:
//                spw.print(" == true");
//            }
        }
        int lineNumber = visit(6, value);
        if (this.firstOffset <= this.previousOffset &&
            ifInstruction.getOffset() <= this.lastOffset)
        {
            this.printer.print(' ');
            this.printer.print(CMP_NAMES[ifInstruction.getCmp()]);
            this.printer.print(' ');
            this.printer.printNumeric("0");
        }
        return lineNumber;
    }

    protected int writeIfCmpTest(IfCmp ifCmpInstruction)
    {
        int lineNumber = visit(6, ifCmpInstruction.getValue1());

        int nextOffset = this.previousOffset + 1;

        if (this.firstOffset <= this.previousOffset &&
            nextOffset <= this.lastOffset)
        {
            this.printer.print(lineNumber, ' ');
            this.printer.print(CMP_NAMES[ifCmpInstruction.getCmp()]);
            this.printer.print(' ');
        }

        return visit(6, ifCmpInstruction.getValue2());
    }

    protected int writeIfXNullTest(IfInstruction ifXNull)
    {
        int lineNumber = visit(6, ifXNull.getValue());

        if (this.firstOffset <= this.previousOffset &&
            ifXNull.getOffset() <= this.lastOffset)
        {
            this.printer.print(lineNumber, ' ');
            this.printer.print(CMP_NAMES[ifXNull.getCmp()]);
            this.printer.print(' ');
            this.printer.printKeyword("null");
        }

        return lineNumber;
    }

    protected int writeComplexConditionalBranchInstructionTest(
        ComplexConditionalBranchInstruction ccbi)
    {
        List<Instruction> branchList = ccbi.getInstructions();
        int length = branchList.size();

        if (length > 1)
        {
            String operator =
                ccbi.getCmp()==ByteCodeConstants.CMP_AND ? " && " : " || ";
            Instruction instruction = branchList.get(0);
            int lineNumber = instruction.getLineNumber();

            int nextOffset = this.previousOffset + 1;

            if (this.firstOffset <= this.previousOffset &&
                nextOffset <= this.lastOffset) {
                this.printer.print(lineNumber, "");
            }

            lineNumber = visit(ccbi, instruction, true);

            nextOffset = this.previousOffset + 1;

            if (this.firstOffset <= this.previousOffset &&
                nextOffset <= this.lastOffset) {
                this.printer.print(lineNumber, "");
            }

            for (int i=1; i<length; i++)
            {
                instruction = branchList.get(i);

                nextOffset = this.previousOffset + 1;

                if (this.firstOffset <= this.previousOffset &&
                    nextOffset <= this.lastOffset)
                {
                    this.printer.print(lineNumber, operator);
                    this.printer.print(instruction.getLineNumber(), "");
                }

                lineNumber = visit(ccbi, instruction, true);

                if (this.firstOffset <= this.previousOffset &&
                    ccbi.getOffset() <= this.lastOffset) {
                    this.printer.print(lineNumber, "");
                }
            }

            return lineNumber;
        }
        if (length > 0)
        {
            return visit(branchList.get(0));
        }
        return Instruction.UNKNOWN_LINE_NUMBER;
    }

    private int writeIInc(IInc iinc)
    {
        int lineNumber = iinc.getLineNumber();

        if (this.firstOffset <= this.previousOffset &&
            iinc.getOffset() <= this.lastOffset)
        {
            String lvName = null;

            LocalVariable lv =
                this.localVariables.getLocalVariableWithIndexAndOffset(
                        iinc.getIndex(), iinc.getOffset());

            if (lv != null)
            {
                int lvNameIndex = lv.getNameIndex();
                if (lvNameIndex > 0) {
                    lvName = constants.getConstantUtf8(lvNameIndex);
                }
            }

            if (lvName == null)
            {
                //new RuntimeException("local variable not found")
                //    .printStackTrace();
                writeError(lineNumber);
            }
            else
            {
                this.printer.print(lineNumber, lvName);
            }

            switch (iinc.getCount())
            {
            case -1:
                this.printer.print(lineNumber, "--");
                break;
            case 1:
                this.printer.print(lineNumber, "++");
                break;
            default:
                if (iinc.getCount() >= 0)
                {
                    this.printer.print(lineNumber, " += ");
                    this.printer.printNumeric(lineNumber, String.valueOf(iinc.getCount()));
                }
                else
                {
                    this.printer.print(lineNumber, " -= ");
                    this.printer.printNumeric(lineNumber, String.valueOf(-iinc.getCount()));
                }
            }
        }

        return lineNumber;
    }

    private void writeError(int lineNumber) {
        this.printer.startOfError();
        this.printer.print(lineNumber, "???");
        this.printer.endOfError();
    }

    private int writePreInc(IncInstruction ii)
    {
        int lineNumber = ii.getLineNumber();

        if (this.firstOffset <= this.previousOffset &&
            ii.getOffset() <= this.lastOffset)
        {
            int count = ii.getCount();
            switch (count)
            {
            case -1:
                this.printer.print(lineNumber, "--");
                lineNumber = visit(ii.getValue());
                break;
            case 1:
                this.printer.print(lineNumber, "++");
                lineNumber = visit(ii.getValue());
                break;
            default:
                lineNumber = visit(ii.getValue());
                if (count >= 0)
                {
                    this.printer.print(lineNumber, " += ");
                    this.printer.printNumeric(lineNumber, String.valueOf(count));
                }
                else
                {
                    this.printer.print(lineNumber, " -= ");
                    this.printer.printNumeric(lineNumber, String.valueOf(-count));
                }
                break;
            }
        }

        return lineNumber;
    }

    private int writePostInc(IncInstruction ii)
    {
        int lineNumber = ii.getLineNumber();

        if (this.firstOffset <= this.previousOffset &&
            ii.getOffset() <= this.lastOffset)
        {
            switch (ii.getCount())
            {
            case -1:
                lineNumber = visit(ii.getValue());
                this.printer.print(lineNumber, "--");
                break;
            case 1:
                lineNumber = visit(ii.getValue());
                this.printer.print(lineNumber, "++");
                break;
            default:
                lineNumber = visit(ii.getValue());

                if (ii.getCount() >= 0)
                {
                    this.printer.print(lineNumber, " += ");
                    this.printer.printNumeric(lineNumber, String.valueOf(ii.getCount()));
                }
                else
                {
                    this.printer.print(lineNumber, " -= ");
                    this.printer.printNumeric(lineNumber, String.valueOf(-ii.getCount()));
                }
                break;
            }
        }

        return lineNumber;
    }

    private int writeInvokeNewInstruction(InvokeNew in)
    {
        ConstantCP cmr = this.constants.getConstantMethodref(in.getIndex());
        String internalClassName =
            this.constants.getConstantClassName(cmr.getClassIndex());
        String prefix =
            this.classFile.getThisClassName() +
            StringConstants.INTERNAL_INNER_SEPARATOR;
        ClassFile innerClassFile = null;

        if (internalClassName.startsWith(prefix)) {
            innerClassFile = findInnerClassFile(this.classFile, internalClassName);
        }

        int lineNumber = in.getLineNumber();
        int firstIndex;
        int length = in.getArgs().size();

        ConstantNameAndType cnat =
            this.constants.getConstantNameAndType(cmr.getNameAndTypeIndex());
        String constructorName =
            this.constants.getConstantUtf8(cnat.getNameIndex());
        String constructorDescriptor =
                this.constants.getConstantUtf8(cnat.getSignatureIndex());
        Instruction prefixInstruction = in.getPrefix();
        boolean inferredPrefix = false;
        if (prefixInstruction == null && innerClassFile != null
                && !innerClassFile.isStatic() && !in.getArgs().isEmpty()
                && (innerClassFile.getInternalAnonymousClassName() == null
                    || innerClassFile.getOuterThisField() != null)) {
            Instruction firstArgument = in.getArgs().get(0);
            int separator = internalClassName.lastIndexOf('$');
            List<String> parameters = SignatureUtil.getParameterSignatures(constructorDescriptor);
            if (separator != -1 && !parameters.isEmpty()
                    && (!(firstArgument instanceof ALoad aLoad) || (aLoad.getIndex() != 0))
                    && ("L" + internalClassName.substring(0, separator) + ";")
                            .equals(parameters.get(0))) {
                prefixInstruction = firstArgument;
                inferredPrefix = true;
            }
        }
        if (prefixInstruction != null) {
            // print 'dot new' pattern 'exp.' in 'exp.new A(...)'
            visit(prefixInstruction);
        }

        MethodTypes methodTypes =
                typeMaker.makeMethodTypes(internalClassName, constructorName, constructorDescriptor);

        boolean varArgs = methodTypes.isVarArgs();

        if (innerClassFile == null)
        {
            // Normal new invoke
            firstIndex = inferredPrefix ? 1 : 0;
        }
        else if (innerClassFile.getInternalAnonymousClassName() == null)
        {
            // Inner class new invoke
            firstIndex = computeFirstIndex(innerClassFile.getAccessFlags(), in);
            if (inferredPrefix) {
                firstIndex = Math.max(firstIndex, 1);
                while (firstIndex < in.getArgs().size()
                        && (in.getArgs().get(firstIndex) == prefixInstruction
                            || in.getArgs().get(firstIndex).getOffset()
                                == prefixInstruction.getOffset())) {
                    firstIndex++;
                }
            }
        }
        else
        {
            // Anonymous new invoke
            firstIndex = computeFirstIndex(this.methodAccessFlags, in);
            if (inferredPrefix) {
                firstIndex = skipInferredPrefix(firstIndex, in.getArgs(), prefixInstruction);
            }
            // Search parameter count of super constructor
            Method constructor =
                innerClassFile.getMethod(constructorName, constructorDescriptor);
            if (constructor != null)
            {
                length =
                    firstIndex + constructor.getSuperConstructorParameterCount();
//                if (length > in.args.size()) {
//                    throw new IllegalStateException();
//                }
            }
        }

        if (this.firstOffset <= this.previousOffset && this.previousOffset < this.lastOffset)
        {
            if (prefixInstruction != null) {
                this.printer.print('.');
            }
            this.printer.printKeyword(lineNumber, "new");
            this.printer.print(' ');

            if (innerClassFile == null || innerClassFile.getInternalAnonymousClassName() == null)
            {
                // Normal or inner class new invoke
                String typeName;
                int idxOfDollar = internalClassName.indexOf('$');
                int lastIdxOfDollar = internalClassName.lastIndexOf('$');
                if (idxOfDollar != lastIdxOfDollar && internalClassName.substring(idxOfDollar + 1, lastIdxOfDollar).matches("\\d+")) {
                    typeName = SignatureUtil.createTypeName(internalClassName.substring(lastIdxOfDollar + 1));
                } else {
                    typeName = SignatureUtil.createTypeName(internalClassName);
                    if (prefixInstruction != null) { // pattern a.new A(...)
                        String prefixSignature = prefixInstruction.getReturnedSignature(
                                classFile, localVariables);
                        String sig = SignatureUtil.getInternalName(
                                eraseTypeArguments(prefixSignature));
                        typeName = typeName.replace(sig + '$', "");
                    }
                }
                SignatureWriter.writeConstructor(
                    this.loader, this.printer, this.referenceMap,
                    this.classFile,
                    typeName,
                    constructorDescriptor);
                boolean omitDiamond = this.suppressDiamond;
                this.suppressDiamond = false;
                if (this.classFile.getMajorVersion() >= Const.MAJOR_1_7 && !omitDiamond) {
                    TypeTypes newInvokeType = typeMaker.makeTypeTypes(internalClassName);
                    BaseTypeParameter typeParameters = Optional.ofNullable(newInvokeType).map(TypeTypes::getTypeParameters).orElse(null);
                    if (typeParameters != null
                            && !hasUncheckedDiamondArg(in, internalClassName, constructorName, constructorDescriptor)) {
                        this.printer.print("<>");
                    }
                }
                //writeArgs(in.lineNumber, 0, in.args);
            } else {
                // Anonymous new invoke
                SignatureWriter.writeConstructor(
                    this.loader, this.printer, this.referenceMap, this.classFile,
                    SignatureUtil.createTypeName(innerClassFile.getInternalAnonymousClassName()),
                    constructorDescriptor);
                TypeTypes newInvokeType = typeMaker.makeTypeTypes(internalClassName);
                BaseTypeArgument typeArguments = searchTypeArguments(newInvokeType);
                visitTypeArgumentList(typeArguments);
            }
        }

        int parameterOffset = prefixInstruction != null && !inferredPrefix ? 1 : 0;
        Instruction prevReceiver = this.currentCallReceiver;
        this.currentCallReceiver = null;
        try {
            return writeArgs(
                    in.getLineNumber(), firstIndex, length, in.getArgs(), varArgs,
                    new MethodReference(
                            internalClassName, constructorName, constructorDescriptor,
                            parameterOffset, false));
        } finally {
            this.currentCallReceiver = prevReceiver;
        }
    }

    private static int skipInferredPrefix(
            int firstIndex, List<Instruction> arguments, Instruction prefix)
    {
        firstIndex = Math.max(firstIndex, 1);
        while (firstIndex < arguments.size()
                && (arguments.get(firstIndex) == prefix
                    || arguments.get(firstIndex).getOffset() == prefix.getOffset())) {
            firstIndex++;
        }
        return firstIndex;
    }

    private static String eraseTypeArguments(String signature)
    {
        int depth = 0;
        StringBuilder result = new StringBuilder(signature.length());
        for (int i = 0; i < signature.length(); i++) {
            char c = signature.charAt(i);
            if (c == '<') {
                depth++;
            } else if (c == '>') {
                depth--;
            } else if (depth == 0) {
                result.append(c);
            }
        }
        return result.toString();
    }

    private void writeInvokeDynamic(Instruction instruction)
    {
        if (instruction instanceof ArrayReference ref) {
            writeArrayReference(ref);
        } else if (instruction instanceof ConstructorReference ref) {
            writeConstructorReference(ref);
        } else if (instruction instanceof StaticMethodReference ref) {
            writeStaticMethodReference(ref);
        } else if (instruction instanceof jd.core.model.instruction.bytecode.instruction.MethodReference ref) {
            writeMethodReference(ref);
        }
    }

    private void writeArrayReference(ArrayReference ref)
    {
        int dim = SignatureUtil.countDimensionOfArray(ref.getDescriptor());
        this.printer.print(ref.getObjectType().getName());
        for (int i = 0; i < dim; i++) {
            this.printer.print("[]");
        }
        this.printer.print("::new");
    }

    private void writeConstructorReference(ConstructorReference ref)
    {
        this.printer.print(ref.getObjectType().getName());
        this.printer.print("::new");
    }

    private void writeStaticMethodReference(StaticMethodReference ref)
    {
        // The name which the other references to the type have: Rule.Phoneme, not Phoneme, for a type of another class
        writeTypeName(ref.getInternalTypeName());
        this.printer.print("::");
        this.printer.print(ref.getName());
    }

    private void writeMethodReference(jd.core.model.instruction.bytecode.instruction.MethodReference ref)
    {
        List<Instruction> parameters = ref.getParameters();
        if (!parameters.isEmpty()) {
            Instruction parameter = parameters.get(0);
            // The first captured value is the receiver of the method: a local variable, 'Outer.this', a field, a call...
            if (parameter instanceof DupLoad dupLoad) {
                writeMethodReferenceReceiver(dupLoad.getDupStore().getObjectref());
            } else {
                writeMethodReferenceReceiver(parameter);
            }
        }
        this.printer.print("::");
        this.printer.print(ref.getName());
    }

    private void writeMethodReferenceReceiver(Instruction receiver)
    {
        if (!(receiver instanceof CheckCast cast)) {
            visit(receiver);
        } else if (cast.getObjectref() instanceof Invokestatic call && hasTypeOfCast(call, cast)) {
            // The type of a generic call such as Objects.requireNonNull(x) is inferred from its argument: no cast
            visit(call);
        } else {
            // The cast must not apply to the whole method reference
            this.printer.print('(');
            visit(receiver);
            this.printer.print(')');
        }
    }

    /** The argument of the call already has the type of the cast: it is the type that the compiler infers for the call. */
    private boolean hasTypeOfCast(Invokestatic call, CheckCast cast)
    {
        String castSignature = cast.getReturnedSignature(this.classFile, this.localVariables);
        return call.getArgs().stream().findFirst()
            .map(argument -> argument.getReturnedSignature(this.classFile, this.localVariables))
            .map(argumentSignature -> castSignature.equals(eraseTypeArguments(argumentSignature)))
            .orElse(false);
    }

    private static ClassFile findInnerClassFile(
            ClassFile owner, String internalClassName)
    {
        ClassFile result = owner.getInnerClassFile(internalClassName);
        if (result != null || owner.getInnerClassFiles() == null) {
            return result;
        }
        for (ClassFile child : owner.getInnerClassFiles()) {
            result = findInnerClassFile(child, internalClassName);
            if (result != null) {
                return result;
            }
        }
        return null;
    }

    private void writeRecordPattern(List<LocalVariable> components)
    {
        PatternSwitchLabelWriter.writeComponents(
            this.loader, this.printer, this.referenceMap, this.classFile, components);
    }

    private static boolean declaresOwnMembers(ClassFile anonymousClassFile)
    {
        for (Field field : anonymousClassFile.getFields()) {
            if ((field.getAccessFlags() & Const.ACC_SYNTHETIC) == 0) {
                return true;
            }
        }
        ConstantPool constants = anonymousClassFile.getConstantPool();
        for (Method method : anonymousClassFile.getMethods()) {
            if ((method.getAccessFlags() & (Const.ACC_SYNTHETIC | Const.ACC_BRIDGE)) == 0
                    && method.getNameIndex() != constants.getInstanceConstructorIndex()
                    && method.getNameIndex() != constants.getClassConstructorIndex()
                    && !method.isOverride(anonymousClassFile)) {
                return true;
            }
        }
        return false;
    }

    /**
     * {@code new Builder<>().keyType(type)}: a diamond which receives a call has no target and infers Object, which a
     * parameter declared {@code DataType<? super K>} then rejects. The class is instantiated raw.
     */
    private boolean hasDiamondReceiverRejectingArguments(
            InvokeNoStaticInstruction call, ConstantCP cmr, ConstantNameAndType cnat)
    {
        if (!(call.getObjectref() instanceof InvokeNew creation) || !creation.getArgs().isEmpty()) {
            return false;
        }
        MethodTypes types = typeMaker.makeMethodTypes(constants.getConstantClassName(cmr.getClassIndex()),
                constants.getConstantUtf8(cnat.getNameIndex()), constants.getConstantUtf8(cnat.getSignatureIndex()));
        BaseType parameters = types == null ? null : types.getParameterTypes();
        if (parameters == null) {
            return false;
        }
        String signature = declaredMethodSignature(new MethodReference(
                constants.getConstantClassName(cmr.getClassIndex()),
                constants.getConstantUtf8(cnat.getNameIndex()), constants.getConstantUtf8(cnat.getSignatureIndex())));
        for (Type parameter : parameters) {
            if (parameter instanceof ObjectType type
                    && type.getTypeArguments() instanceof WildcardSuperTypeArgument wildcard
                    && wildcard.type() instanceof GenericType variable
                    && !isInferredWithoutReceiver(variable.getName(), types.getTypeParameters(), signature)) {
                return true;
            }
        }
        return false;
    }

    /**
     * A variable of the method is inferred from the arguments, which a diamond does not hinder, whereas a raw receiver
     * would erase the exceptions which the method throws. Not if a bound of the method names a variable of the class,
     * such as {@code <E extends List<T>>}: the diamond then infers Object for it.
     */
    private static boolean isInferredWithoutReceiver(String name, BaseTypeParameter own, String signature)
    {
        if (!declares(own, name)) {
            return false;
        }
        if (signature == null) {
            return true;
        }
        Matcher variable = TYPE_VARIABLE_IN_SIGNATURE.matcher(signature.substring(0, signature.indexOf('(')));
        while (variable.find()) {
            if (!declares(own, variable.group(1))) {
                return false;
            }
        }
        return true;
    }

    private static boolean declares(BaseTypeParameter typeParameters, String name)
    {
        if (typeParameters != null) {
            for (TypeParameter typeParameter : typeParameters) {
                if (typeParameter.getIdentifier().equals(name)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean hasUncheckedDiamondArg(
            InvokeNew invokeNew, String internalClassName, String constructorName, String constructorDescriptor)
    {
        String ctorSig = declaredMethodSignature(
                new MethodReference(internalClassName, constructorName, constructorDescriptor));
        if (ctorSig != null && ctorSig.indexOf('^') != -1) {
            return false;
        }
        boolean foundUnchecked = false;
        for (Instruction arg : invokeNew.getArgs()) {
            if (arg.getOpcode() == Const.INVOKEDYNAMIC) {
                return false;
            }
            if (isGetClassCall(arg) || isRawSerializableCast(arg)) {
                foundUnchecked = true;
            }
        }
        return foundUnchecked;
    }

    private boolean isGetClassCall(Instruction arg)
    {
        if (!(arg instanceof InvokeNoStaticInstruction call)) {
            return false;
        }
        ConstantCP callRef = constants.getConstantMethodref(call.getIndex());
        ConstantNameAndType callNat = constants.getConstantNameAndType(callRef.getNameAndTypeIndex());
        return "getClass".equals(constants.getConstantUtf8(callNat.getNameIndex()))
                && "()Ljava/lang/Class;".equals(constants.getConstantUtf8(callNat.getSignatureIndex()));
    }

    private boolean isRawSerializableCast(Instruction arg)
    {
        if (!(arg instanceof CheckCast cc)) {
            return false;
        }
        String sig = cc.getReturnedSignature(classFile, localVariables);
        return sig != null && sig.indexOf('<') == -1 && "Ljava/io/Serializable;".equals(sig);
    }

    private static BaseTypeArgument searchTypeArguments(TypeTypes newInvokeType) {
        if (newInvokeType == null) {
            return null;
        }
        ObjectType superType = newInvokeType.getSuperType();
        if (superType != null && superType.getTypeArguments() != null) {
            return superType.getTypeArguments();
        }
        BaseType interfaces = newInvokeType.getInterfaces();
        if (interfaces != null) {
            for (Type interf : interfaces) {
                if (interf instanceof ObjectType ot && ot.getTypeArguments() != null) {
                    return ot.getTypeArguments();
                }
            }
        }
        return null;
    }

    private static int computeFirstIndex(int accessFlags, InvokeNew in)
    {
        if ((accessFlags & Const.ACC_STATIC) != 0 || in.getArgs().isEmpty()) {
            return 0;
        }
        Instruction arg0 = in.getArgs().get(0);
        if (arg0.getOpcode() == Const.ALOAD &&
            ((ALoad)arg0).getIndex() == 0)
        {
            return 1;
        }
        return 0;
    }

    private int writeEnumValueInstruction(InvokeNew in)
    {
        int lineNumber = in.getLineNumber();

        ConstantFieldref cfr = constants.getConstantFieldref(in.getEnumValueFieldRefIndex());
        ConstantNameAndType cnat = constants.getConstantNameAndType(
            cfr.getNameAndTypeIndex());

        String internalClassName = classFile.getThisClassName();
        String name = constants.getConstantUtf8(cnat.getNameIndex());
        String descriptor = constants.getConstantUtf8(cnat.getSignatureIndex());

        this.printer.addNewLinesAndPrefix(lineNumber);
        this.printer.printStaticFieldDeclaration(
            internalClassName, name, descriptor);

        if (in.getArgs().size() > 2) {
            lineNumber = writeArgs(lineNumber, 2, in.getArgs().size(), in.getArgs(), false);
        }

        return lineNumber;
    }

    private int writeGetField(GetField getField)
    {
        int lineNumber = getField.getLineNumber();
        ConstantFieldref cfr = constants.getConstantFieldref(getField.getIndex());
        ConstantNameAndType cnat =
            constants.getConstantNameAndType(cfr.getNameAndTypeIndex());
        Field field =
            this.classFile.getField(cnat.getNameIndex(), cnat.getSignatureIndex());
        Instruction objectref = getField.getObjectref();
        if (field == null && objectref.getOpcode() == ByteCodeConstants.OUTERTHIS)
        {
            String ownerName = constants.getConstantClassName(cfr.getClassIndex());
            for (ClassFile outerClass = classFile.getOuterClass(); outerClass != null;
                    outerClass = outerClass.getOuterClass()) {
                if (outerClass.getThisClassName().equals(ownerName)) {
                    String fieldName = constants.getConstantUtf8(cnat.getNameIndex());
                    String fieldSignature = constants.getConstantUtf8(cnat.getSignatureIndex());
                    field = outerClass.getField(fieldName, fieldSignature);
                    break;
                }
            }
        }
        if (field != null &&
            field.getOuterMethodLocalVariableNameIndex() != UtilConstants.INVALID_INDEX)
        {
            // Specificite des classes anonymes : affichage du nom du champs de
            // la méthode englobante plutot que le nom du champs
            if (this.firstOffset <= this.previousOffset &&
                getField.getOffset() <= this.lastOffset)
            {
                String internalClassName =
                    this.constants.getConstantClassName(cfr.getClassIndex());
                String fieldName = field.getOuterMethodLocalVariableName();
                if (this.keywordSet.contains(fieldName)) {
                    fieldName = StringConstants.JD_FIELD_PREFIX + fieldName;
                }
                String descriptor =
                    this.constants.getConstantUtf8(cnat.getSignatureIndex());
                this.printer.printField(
                    lineNumber, internalClassName, fieldName,
                    descriptor, this.classFile.getThisClassName());
            }
        }
        else
        {
            // Cas normal
            boolean displayPrefix = false;

            if (this.localVariables.containsLocalVariableWithNameIndex(cnat.getNameIndex()))
            {
                if (objectref.getOpcode() == Const.ALOAD) {
                    if (((ALoad)objectref).getIndex() == 0) {
                        displayPrefix = true;
                    }
                } else if (objectref.getOpcode() == ByteCodeConstants.OUTERTHIS && !needAPrefixForThisField(
                        cnat.getNameIndex(), cnat.getSignatureIndex(),
                        (GetStatic)objectref)) {
                    displayPrefix = true;
                }
            }

            String fieldName = this.constants.getConstantUtf8(cnat.getNameIndex());
            if (fieldName.startsWith("val$") && field != null && (field.getAccessFlags() & Const.ACC_SYNTHETIC) != 0) {
                fieldName = fieldName.substring(4);
                field.setOuterLocalVariable(true);
            }

            if (this.firstOffset <= this.previousOffset &&
                objectref.getOffset() <= this.lastOffset)
            {
                if (!displayPrefix)
                {
                    this.printer.addNewLinesAndPrefix(lineNumber);
                    this.printer.startOfOptionalPrefix();
                }

                if (field == null || !field.isOuterLocalVariable()) {
                    lineNumber = visit(getField, objectref);
                    this.printer.print(lineNumber, '.');
                }

                if (!displayPrefix)
                {
                    this.printer.endOfOptionalPrefix();
                }
            }

            if (this.firstOffset <= this.previousOffset &&
                getField.getOffset() <= this.lastOffset)
            {
                String internalClassName =
                    this.constants.getConstantClassName(cfr.getClassIndex());
                if (this.keywordSet.contains(fieldName)) {
                    fieldName = StringConstants.JD_FIELD_PREFIX + fieldName;
                }
                String descriptor =
                    this.constants.getConstantUtf8(cnat.getSignatureIndex());
                this.printer.printField(
                    lineNumber, internalClassName, fieldName,
                    descriptor, this.classFile.getThisClassName());
            }
        }

        return lineNumber;
    }

    /**
     * A cast is not a statement: a discarded signature-polymorphic result is boxed, which keeps the cast giving the
     * return type of the call site.
     */
    private int writeDiscardedValue(Pop pop)
    {
        Instruction value = pop.getObjectref();
        if (requiresDiscardedDeclaration(value)) {
            return writeDiscardedDeclaration(pop, value);
        }
        String castSignature = null;
        if (value instanceof InvokeNoStaticInstruction insi) {
            ConstantCP cmr = this.constants.getConstantMethodref(insi.getIndex());
            castSignature = signaturePolymorphicCastSignature(this.constants, insi.getOpcode(), cmr,
                    this.constants.getConstantNameAndType(cmr.getNameAndTypeIndex()));
        }
        if (castSignature == null || this.firstOffset > this.previousOffset || value.getOffset() > this.lastOffset) {
            return visit(value);
        }
        // Qualified: a class of the source may be named like the wrapper
        this.printer.print(value.getLineNumber(), "java.lang." + PRIMITIVE_WRAPPERS.get(castSignature));
        this.printer.print(value.getLineNumber(), ".valueOf(");
        int lineNumber = visit(value);
        this.printer.print(lineNumber, ')');
        return lineNumber;
    }

    /** A discarded arithmetic expression, literal or array creation is not a Java statement expression. */
    private static boolean requiresDiscardedDeclaration(Instruction value)
    {
        return switch (value.getOpcode()) {
            case ByteCodeConstants.BINARYOP, Const.LDC, Const.LDC2_W, Const.NEWARRAY, Const.ANEWARRAY,
                    Const.MULTIANEWARRAY, ByteCodeConstants.INITARRAY, ByteCodeConstants.NEWANDINITARRAY -> true;
            default -> false;
        };
    }

    private int writeDiscardedDeclaration(Pop pop, Instruction value)
    {
        String signature = returnedSignatureOf(value);
        if (signature != null && this.firstOffset <= this.previousOffset && this.previousOffset + 1 <= this.lastOffset) {
            int lineNumber = MinLineNumberVisitor.visit(value);
            this.printer.addNewLinesAndPrefix(lineNumber);
            SignatureWriter.writeSignature(this.loader, this.printer, this.referenceMap, this.classFile, signature);
            StringBuilder name = new StringBuilder("discardedValue").append(pop.getOffset());
            while (isDiscardedNameUsed(name.toString())) {
                name.append('$');
            }
            this.printer.print(lineNumber, ' ');
            this.printer.print(lineNumber, name.toString());
            this.printer.print(lineNumber, " = ");
        }
        return visit(value);
    }

    /** Local names and any referenced field names are present in the constant pool. */
    private boolean isDiscardedNameUsed(String name)
    {
        return IntStream.range(1, this.constants.size())
                .anyMatch(i -> this.constants.get(i) instanceof ConstantUtf8 utf8 && name.equals(utf8.getBytes()));
    }

    private int writeInvokeNoStaticInstruction(InvokeNoStaticInstruction insi)
    {
        ConstantCP cmr = constants.getConstantMethodref(insi.getIndex());
        ConstantNameAndType cnat =
            constants.getConstantNameAndType(cmr.getNameAndTypeIndex());
        String polyCast = signaturePolymorphicCastSignature(this.constants, insi.getOpcode(), cmr, cnat);
        // The cast opens the call: it is written where the next token is, not where the call ends, which the
        // body of an anonymous class given as argument leaves in a later part of the source
        if (polyCast != null
                && this.firstOffset <= this.previousOffset
                && this.previousOffset + 1 <= this.lastOffset) {
            this.printer.print(insi.getLineNumber(), '(');
            SignatureWriter.writeSignature(
                    this.loader, this.printer, this.referenceMap, this.classFile, polyCast);
            this.printer.print(insi.getLineNumber(), ')');
        }
        boolean thisInvoke = false;

        if (insi.getObjectref().getOpcode() == Const.ALOAD &&
            ((ALoad)insi.getObjectref()).getIndex() == 0)
        {
            ALoad aload = (ALoad)insi.getObjectref();
            LocalVariable lv =
                this.localVariables.getLocalVariableWithIndexAndOffset(
                        aload.getIndex(), aload.getOffset());

            if (lv != null && lv.getNameIndex() != -1)
            {
                String name = this.constants.getConstantUtf8(lv.getNameIndex());
                if (StringConstants.THIS_LOCAL_VARIABLE_NAME.equals(name)) {
                    thisInvoke = true;
                }
            }
        }

        boolean varArgs = false;

        if (thisInvoke)
        {
            int nextOffset = this.previousOffset + 1;

            if (this.firstOffset <= this.previousOffset &&
                nextOffset <= this.lastOffset)
            {
                String internalClassName =
                    this.constants.getConstantClassName(cmr.getClassIndex());
                String methodName = constants.getConstantUtf8(cnat.getNameIndex());
                if (this.keywordSet.contains(methodName)) {
                    methodName = StringConstants.JD_METHOD_PREFIX + methodName;
                }
                String descriptor =
                    this.constants.getConstantUtf8(cnat.getSignatureIndex());
                // Methode de la classe courante : elimination du prefix 'this.'
                this.printer.printMethod(
                    insi.getLineNumber(), internalClassName, methodName,
                    descriptor, this.classFile.getThisClassName());

                MethodTypes methodTypes = typeMaker.makeMethodTypes(internalClassName, methodName, descriptor);
                varArgs = methodTypes.isVarArgs();
            }
        }
        else
        {
            boolean displayPrefix =
                insi.getObjectref().getOpcode() != ByteCodeConstants.OUTERTHIS ||
            needAPrefixForThisMethod(
                cnat.getNameIndex(), cnat.getSignatureIndex(),
                (GetStatic)insi.getObjectref());

            int lineNumber = MinLineNumberVisitor.visit(insi.getObjectref());

            if (!displayPrefix)
            {
                this.printer.addNewLinesAndPrefix(lineNumber);
                this.printer.startOfOptionalPrefix();
            }

            String streamElementSignature = getStreamElementSignature(insi, cmr, cnat);
            if (streamElementSignature == null) {
                boolean previousSuppressDiamond = this.suppressDiamond;
                this.suppressDiamond = hasDiamondReceiverRejectingArguments(insi, cmr, cnat);
                try {
                    visit(insi, insi.getObjectref());
                } finally {
                    this.suppressDiamond = previousSuppressDiamond;
                }
            } else {
                this.printer.print(lineNumber, '(');
                this.printer.print(lineNumber, '(');
                SignatureWriter.writeSignature(
                        this.loader, this.printer, this.referenceMap, this.classFile,
                        "Ljava/util/stream/Stream<" + streamElementSignature + ">;");
                this.printer.print(lineNumber, ')');
                this.printer.print(lineNumber, '(');
                SignatureWriter.writeSignature(
                        this.loader, this.printer, this.referenceMap, this.classFile,
                        "Ljava/util/stream/Stream;");
                this.printer.print(lineNumber, ')');
                visit(insi, insi.getObjectref());
                this.printer.print(lineNumber, ')');
            }

            int nextOffset = this.previousOffset + 1;
            lineNumber = insi.getLineNumber();

            if (this.firstOffset <= this.previousOffset &&
                nextOffset <= this.lastOffset)
            {
                this.printer.print(lineNumber, '.');
            }

            if (!displayPrefix)
            {
                this.printer.endOfOptionalPrefix();
            }

            nextOffset = this.previousOffset + 1;

            if (this.firstOffset <= this.previousOffset &&
                nextOffset <= this.lastOffset)
            {
                String internalClassName =
                    this.constants.getConstantClassName(cmr.getClassIndex());
                String methodName = constants.getConstantUtf8(cnat.getNameIndex());
                if (this.keywordSet.contains(methodName)) {
                    methodName = StringConstants.JD_METHOD_PREFIX + methodName;
                }
                String descriptor =
                    this.constants.getConstantUtf8(cnat.getSignatureIndex());
                this.printer.printMethod(
                    lineNumber, internalClassName, methodName,
                    descriptor, this.classFile.getThisClassName());

                MethodTypes methodTypes = typeMaker.makeMethodTypes(internalClassName, methodName, descriptor);
                varArgs = methodTypes.isVarArgs();
            }
        }

        String internalClassName = constants.getConstantClassName(cmr.getClassIndex());
        String methodName = constants.getConstantUtf8(cnat.getNameIndex());
        String descriptor = constants.getConstantUtf8(cnat.getSignatureIndex());
        Instruction prevReceiver = this.currentCallReceiver;
        this.currentCallReceiver = insi.getObjectref();
        try {
            return writeArgs(
                    insi.getLineNumber(), 0, insi.getArgs().size(), insi.getArgs(), varArgs,
                    new MethodReference(
                            internalClassName, methodName,
                            // (the type variables of a method of another receiver, of the same class, are not those of this class)
                            isCalledOnThis(insi) ? resolveMethodSignature(internalClassName, methodName, descriptor) : descriptor));
        } finally {
            this.currentCallReceiver = prevReceiver;
        }
    }

    private String getStreamElementSignature(
            InvokeNoStaticInstruction instruction, ConstantCP methodReference,
            ConstantNameAndType nameAndType)
    {
        if (!"java/util/stream/Stream".equals(
                    constants.getConstantClassName(methodReference.getClassIndex()))
                || !"collect".equals(constants.getConstantUtf8(nameAndType.getNameIndex()))
                || instruction.getArgs().isEmpty()) {
            return null;
        }
        String collectorSignature = instruction.getArgs().get(0)
                .getReturnedSignature(classFile, localVariables);
        if (!(instruction.getObjectref() instanceof Invokestatic receiver)
                || collectorSignature == null) {
            return null;
        }
        ConstantCP receiverMethodReference = constants.getConstantMethodref(receiver.getIndex());
        ConstantNameAndType receiverNameAndType = constants.getConstantNameAndType(
                receiverMethodReference.getNameAndTypeIndex());
        if (!"java/util/stream/Stream".equals(
                    constants.getConstantClassName(receiverMethodReference.getClassIndex()))
                || !"empty".equals(
                    constants.getConstantUtf8(receiverNameAndType.getNameIndex()))) {
            return null;
        }
        int start = collectorSignature.indexOf("<-");
        if (start == -1) {
            return null;
        }
        start += 2;
        char[] chars = collectorSignature.toCharArray();
        int end = SignatureUtil.skipSignature(chars, chars.length, start);
        return collectorSignature.substring(start, end);
    }

    /** {@code (Function<Path, String> & Serializable) PathUtils::name}: the type is that of the parameter, as it is declared */
    private int writeSerializableLambdaArgument(int lineNumber, CheckCast cast, int parameterIndex, MethodReference methodReference)
    {
        String castSignature = cast.getReturnedSignature(classFile, localVariables);
        String descriptor = methodReference.descriptor();
        if (descriptor != null && methodReference.internalClassName() != null) {
            String signature = resolveMethodSignature(methodReference.internalClassName(), methodReference.methodName(), descriptor);
            List<String> parameters = SignatureUtil.getParameterSignatures(signature);
            // (the parameter has the type of the cast, parameterized)
            if (parameterIndex < parameters.size()
                    && eraseTypeArguments(parameters.get(parameterIndex)).equals(castSignature)) {
                castSignature = parameters.get(parameterIndex);
            }
        }
        this.printer.print(lineNumber, '(');
        SignatureWriter.writeSignature(this.loader, this.printer, this.referenceMap, this.classFile, castSignature);
        this.printer.print(" & ");
        SignatureWriter.writeSignature(
                this.loader, this.printer, this.referenceMap, this.classFile, SignatureUtil.createTypeName(cast.getIntersectionMarker()));
        this.printer.print(lineNumber, ')');
        // (the cast applies to the whole lambda or method reference)
        return visit(2, cast.getObjectref(), false);
    }

    private boolean isCalledOnThis(InvokeNoStaticInstruction call)
    {
        return call.getObjectref() instanceof ALoad load && load.getIndex() == 0 && (this.methodAccessFlags & Const.ACC_STATIC) == 0;
    }

    private String resolveMethodSignature(
            String internalClassName, String methodName, String descriptor)
    {
        if (classFile.getThisClassName().equals(internalClassName)) {
            Method method = classFile.getMethod(methodName, descriptor);
            if (method != null && method.getAttributeSignature() != null) {
                String signature = method.getAttributeSignature().getSignature();
                // Method type parameters are not visible in the calling method.
                return signature.startsWith("<") ? descriptor : signature;
            }
        }
        return descriptor;
    }

    private boolean needAPrefixForThisMethod(
        int methodNameIndex, int methodDescriptorIndex, GetStatic getStatic)
    {
        String methodName = constants.getConstantUtf8(methodNameIndex);
        String methodDescriptor = constants.getConstantUtf8(methodDescriptorIndex);
        if (this.classFile.getMethod(methodName, methodDescriptor) != null)
        {
            // La classe courante contient une method ayant le même nom et la
            // même signature
            return true;
        }

        ConstantFieldref cfr =
            this.constants.getConstantFieldref(getStatic.getIndex());
        String getStaticOuterClassName =
            this.constants.getConstantClassName(cfr.getClassIndex());

        ClassFile outerClassFile = this.classFile.getOuterClass();

        String outerClassName;
        while (outerClassFile != null)
        {
            outerClassName = outerClassFile.getThisClassName();
            if (outerClassName.equals(getStaticOuterClassName)) {
                break;
            }

            if (outerClassFile.getMethod(methodName, methodDescriptor) != null)
            {
                // La classe englobante courante contient une method ayant le
                // même nom et la même signature
                return true;
            }

            outerClassFile = outerClassFile.getOuterClass();
        }

        return false;
    }

    private int writeInvokespecial(InvokeNoStaticInstruction insi)
    {
        ConstantCP cmr = constants.getConstantMethodref(insi.getIndex());
        ConstantNameAndType cnat =
            constants.getConstantNameAndType(cmr.getNameAndTypeIndex());
        boolean thisInvoke = false;
        int firstIndex;

        if (insi.getObjectref().getOpcode() == Const.ALOAD &&
            ((ALoad)insi.getObjectref()).getIndex() == 0)
        {
            ALoad aload = (ALoad)insi.getObjectref();
            LocalVariable lv =
                this.localVariables.getLocalVariableWithIndexAndOffset(
                        aload.getIndex(), aload.getOffset());

            if (lv != null &&
                lv.getNameIndex() == this.constants.getThisLocalVariableNameIndex())
            {
                thisInvoke = true;
            }
        }

        // Appel d'un constructeur?
        if (thisInvoke && cnat.getNameIndex() == constants.getInstanceConstructorIndex())
        {
            if (cmr.getClassIndex() == classFile.getThisClassIndex())
            {
                // Appel d'un constructeur de la classe courante
                if ((this.classFile.getAccessFlags() & Const.ACC_ENUM) == 0)
                {
                    if (this.classFile.isAInnerClass() && !this.classFile.isStatic())
                    {
                        // inner class: firstIndex=1
                        firstIndex = 1;
                    }
                    else
                    {
                        // class: firstIndex=0
                        // static inner class: firstIndex=0
                        firstIndex = 0;
                    }
                }
                else
                {
                    // enum: firstIndex=2
                    // static inner enum: firstIndex=2
                    firstIndex = 2;
                }
            } else // Appel d'un constructeur de la classe mere
            if (this.classFile.isAInnerClass())
            {
                // inner class: firstIndex=1 in case of outer this, else 0
                firstIndex = 0;
                if (!insi.getArgs().isEmpty()) {
                    Instruction instruction = insi.getArgs().get(0);
                    if (instruction instanceof GetStatic getStatic && instruction.getOpcode() == ByteCodeConstants.OUTERTHIS) {
                        ConstantFieldref fieldref = constants.getConstantFieldref(getStatic.getIndex());
                        ConstantNameAndType nameAndType = constants.getConstantNameAndType(fieldref.getNameAndTypeIndex());
                        String name = constants.getConstantUtf8(nameAndType.getNameIndex());
                        String suffix = "$" + classFile.getClassName() + ";";
                        String internalName = classFile.getInternalClassName();
                        if ("this".equals(name) && internalName.endsWith(suffix)) {
                            firstIndex = 1;
                        }
                    }
                }
            }
            else
            {
                // class: firstIndex=0
                firstIndex = 0;
            }
        }
        else
        {
            // Appel a une méthode privee?
            firstIndex = 0;
        }

        boolean varArgs = false;

        if (thisInvoke)
        {
            int nextOffset = this.previousOffset + 1;

            if (this.firstOffset <= this.previousOffset &&
                nextOffset <= this.lastOffset)
            {
                int lineNumber = insi.getLineNumber();

                // Appel d'un constructeur?
                if (cnat.getNameIndex() == constants.getInstanceConstructorIndex())
                {
                    if (cmr.getClassIndex() == classFile.getThisClassIndex())
                    {
                        // Appel d'un constructeur de la classe courante
                        this.printer.printKeyword(lineNumber, "this");
                    }
                    else
                    {
                        if (insi instanceof Invokespecial is && is.getPrefix() != null) {
                            visit(is.getPrefix());
                            this.printer.print('.');
                        }
                        // Appel d'un constructeur de la classe mere
                        this.printer.printKeyword(lineNumber, "super");
                    }
                }
                else
                {
                    // Appel a une méthode privee?
                    String methodName = constants.getConstantUtf8(cnat.getNameIndex());
                    String descriptor = constants.getConstantUtf8(cnat.getSignatureIndex());
                    Method method = this.classFile.getMethod(methodName, descriptor);

                    if (method == null || !method.isPrivate())
                    {
                        // Methode de la classe mere
                        this.printer.printKeyword(lineNumber, "super");
                        this.printer.print(lineNumber, '.');
                    }
                    //else
                    //{
                    //    // Methode de la classe courante : elimination du prefix 'this.'
                    //}

                    String internalClassName =
                        this.constants.getConstantClassName(cmr.getClassIndex());
                    if (this.keywordSet.contains(methodName)) {
                        methodName = StringConstants.JD_METHOD_PREFIX + methodName;
                    }
                    this.printer.printMethod(
                        lineNumber, internalClassName, methodName,
                        descriptor, this.classFile.getThisClassName());
                }
            }
        }
        else
        {
            int lineNumber = insi.getLineNumber();

            visit(insi, insi.getObjectref());

            int nextOffset = this.previousOffset + 1;

            if (this.firstOffset <= this.previousOffset &&
                nextOffset <= this.lastOffset)
            {
                this.printer.print(lineNumber, '.');

                String internalClassName =
                    this.constants.getConstantClassName(cmr.getClassIndex());
                String methodName = constants.getConstantUtf8(cnat.getNameIndex());
                if (this.keywordSet.contains(methodName)) {
                    methodName = StringConstants.JD_METHOD_PREFIX + methodName;
                }
                String descriptor =
                    this.constants.getConstantUtf8(cnat.getSignatureIndex());

                MethodTypes methodTypes =
                        typeMaker.makeMethodTypes(internalClassName, methodName, descriptor);

                varArgs  = methodTypes.isVarArgs();

                this.printer.printMethod(
                    internalClassName, methodName,
                    descriptor, this.classFile.getThisClassName());
            }
        }

        Instruction prevReceiver = this.currentCallReceiver;
        this.currentCallReceiver = insi.getObjectref();
        try {
            return writeArgs(
                insi.getLineNumber(), firstIndex, insi.getArgs().size(), insi.getArgs(), varArgs,
                new MethodReference(
                        constants.getConstantClassName(cmr.getClassIndex()),
                        constants.getConstantUtf8(cnat.getNameIndex()),
                        constants.getConstantUtf8(cnat.getSignatureIndex())));
        } finally {
            this.currentCallReceiver = prevReceiver;
        }
    }

    private int writeInvokestatic(Invokestatic invokestatic)
    {
        boolean varArgs = false;
        ConstantCP cmr = constants.getConstantMethodref(invokestatic.getIndex());
        ConstantNameAndType cnat =
                constants.getConstantNameAndType(cmr.getNameAndTypeIndex());
        String internalClassName = constants.getConstantClassName(cmr.getClassIndex());
        String methodName = constants.getConstantUtf8(cnat.getNameIndex());
        String descriptor = constants.getConstantUtf8(cnat.getSignatureIndex());

        int nextOffset = this.previousOffset + 1;

        if (this.firstOffset <= this.previousOffset &&
            (nextOffset <= this.lastOffset || this.lastOffset == 0))
        {
            int lineNumber = invokestatic.getLineNumber();

            String explicitTypeArg = explicitFactoryTypeArgument(invokestatic);
            if (classFile.getThisClassIndex() != cmr.getClassIndex() || explicitTypeArg != null)
            {
                this.printer.addNewLinesAndPrefix(lineNumber);
                int length = SignatureWriter.writeSignature(
                    this.loader, this.printer,
                    this.referenceMap, this.classFile,
                    SignatureUtil.createTypeName(constants.getConstantClassName(cmr.getClassIndex())));

                if (length > 0)
                {
                    this.printer.print('.');
                }
            }
            if (explicitTypeArg != null)
            {
                this.printer.print('<');
                SignatureWriter.writeSignature(
                    this.loader, this.printer, this.referenceMap, this.classFile, explicitTypeArg);
                this.printer.print('>');
            }

            if (this.keywordSet.contains(methodName)) {
                methodName = StringConstants.JD_METHOD_PREFIX + methodName;
            }

            MethodTypes methodTypes =
                    typeMaker.makeMethodTypes(internalClassName, methodName, descriptor);

            varArgs = methodTypes.isVarArgs();

            this.printer.printStaticMethod(
                lineNumber, internalClassName, methodName, descriptor,
                this.classFile.getThisClassName());
        }

        Instruction prevReceiver = this.currentCallReceiver;
        this.currentCallReceiver = null;
        try {
            return writeArgs(
                invokestatic.getLineNumber(), 0,
                invokestatic.getArgs().size(), invokestatic.getArgs(), varArgs,
                new MethodReference(
                        internalClassName,
                        constants.getConstantUtf8(cnat.getNameIndex()), descriptor));
        } finally {
            this.currentCallReceiver = prevReceiver;
        }
    }

    private int writeArgs(
        int lineNumber, int firstIndex, int length, List<Instruction> args, boolean varArgs)
    {
        return writeArgs(
                lineNumber, firstIndex, length, args, varArgs,
                new MethodReference(null, null, null));
    }

    private int writeArgs(
        int lineNumber, int firstIndex, int length, List<Instruction> args, boolean varArgs,
        MethodReference methodReference)
    {
        if (length > firstIndex)
        {
            int nextOffset = this.previousOffset + 1;

            if (this.firstOffset <= this.previousOffset &&
                nextOffset <= this.lastOffset) {
                this.printer.print(lineNumber, '(');
            }

            if (firstIndex < args.size()) {
                lineNumber = writeArgument(
                        lineNumber, args.get(firstIndex), firstIndex, args, methodReference);
            }
            for (int i=firstIndex+1; i<length && i<args.size(); i++)
            {
                if (varArgs
                        && i == args.size() - 1
                        && args.get(i) instanceof ANewArray aNewArray
                        && aNewArray.getDimension() instanceof IConst dimension
                        && dimension.getValue() == 0) {
                    break;
                }
                nextOffset = this.previousOffset + 1;

                if (this.firstOffset <= this.previousOffset &&
                    nextOffset <= this.lastOffset) {
                    this.printer.print(lineNumber, ", ");
                }

                if (varArgs && i == args.size() - 1 && args.get(i) instanceof InitArrayInstruction iai) {
                    for (Iterator<Instruction> it = iai.getValues().iterator(); it.hasNext();) {
                        Instruction varArg = it.next();
                        lineNumber = visit(varArg);
                        if (it.hasNext()) {
                            this.printer.print(lineNumber, ", ");
                        }
                    }
                } else {
                    lineNumber = writeArgument(
                            lineNumber, args.get(i), i, args, methodReference);
                }
            }

            nextOffset = this.previousOffset + 1;

            if (this.firstOffset <= this.previousOffset &&
                nextOffset <= this.lastOffset) {
                this.printer.print(lineNumber, ')');
            }
        }
        else
        {
            int nextOffset = this.previousOffset + 1;

            if (this.firstOffset <= this.previousOffset &&
                (nextOffset <= this.lastOffset || this.lastOffset == 0)) {
                this.printer.print(lineNumber, "()");
            }
        }

        return lineNumber;
    }

    /** Whether what follows the receiver of the call, its arguments, is written in this part of the instructions */
    private boolean startsThisPartOfTheCall()
    {
        return this.firstOffset <= this.previousOffset && this.previousOffset + 1 <= this.lastOffset;
    }

    /** @return whether the argument is written with the type of the parameter, for the compiler to choose the method */
    private boolean requiresParameterTypeCast(
            Instruction argument, MethodReference methodReference, int parameterIndex, boolean startsThisPart)
    {
        if (argument.getOpcode() == Const.ACONST_NULL && requiresNullCast(methodReference, parameterIndex)) {
            return true;
        }
        if (argument.getOpcode() == Const.INVOKEDYNAMIC && startsThisPart
                && requiresFunctionalCast(methodReference, parameterIndex)) {
            return true;
        }
        String descriptor = methodReference.descriptor();
        return startsThisPart
                && ((methodReference.allowWildcardErasureCast()
                        && requiresWildcardErasureCast(argument, methodReference.methodName(), descriptor, parameterIndex))
                        || requiresGenericParameterCast(argument, descriptor, parameterIndex)
                        || requiresCastToHideMoreSpecificOverload(argument, methodReference, parameterIndex)
                        || requiresCastOfWidenedPrimitive(argument, methodReference, parameterIndex));
    }

    private int writeArgument(
            int lineNumber, Instruction argument, int parameterIndex,
            List<Instruction> args, MethodReference methodReference)
    {
        parameterIndex += methodReference.parameterOffset();
        String descriptor = methodReference.descriptor();
        boolean castWritten = false;
        // A null, a lambda or a method reference fits the parameters of several overloads: the type is written
        // (the body of a lambda splits the call, and so can the body of a lambda of the argument: the type is written
        // with the part of the call which starts the argument only)
        boolean startsThisPart = startsThisPartOfTheCall();
        if (requiresParameterTypeCast(argument, methodReference, parameterIndex, startsThisPart))
        {
            String castSignature = functionalCastSignature(argument, methodReference, parameterIndex);
            if (castSignature == null) {
                castSignature = SignatureUtil.getParameterSignatures(descriptor).get(parameterIndex);
            }
            this.printer.print(lineNumber, '(');
            SignatureWriter.writeSignature(
                    this.loader, this.printer, this.referenceMap, this.classFile,
                    castSignature);
            this.printer.print(lineNumber, ')');
            castWritten = true;
        }
        if (!castWritten && argument instanceof CheckCast cast && cast.getIntersectionMarker() != null
                && cast.getObjectref().getOpcode() == Const.INVOKEDYNAMIC) {
            return writeSerializableLambdaArgument(lineNumber, cast, parameterIndex, methodReference);
        }
        String selfType = castWritten || !startsThisPart ? null : selfBoundTypeParameterFor(argument, methodReference, parameterIndex);
        if (selfType != null) {
            this.printer.print(lineNumber, '(');
            this.printer.print(lineNumber, selfType);
            this.printer.print(lineNumber, ')');
            castWritten = true;
        }
        if (!castWritten && startsThisPart) {
            String uncheckedSig = resolveUncheckedArgumentCast(argument, args, methodReference, parameterIndex);
            if (uncheckedSig != null) {
                this.printer.print(lineNumber, '(');
                SignatureWriter.writeSignature(
                        this.loader, this.printer, this.referenceMap, this.classFile, uncheckedSig);
                this.printer.print(lineNumber, ')');
                castWritten = true;
            }
        }
        recordFactoryTypeArgument(argument, methodReference, parameterIndex);
        // The cast applies to a lambda or to a method reference without parentheses
        return castWritten && argument.getOpcode() != Const.INVOKEDYNAMIC ? visit(2, argument, true) : visit(argument);
    }

    private String resolveUncheckedArgumentCast(
            Instruction argument, List<Instruction> args,
            MethodReference methodReference, int parameterIndex)
    {
        String uncheckedSig = uncheckedSuperConstructorCastFor(argument, methodReference, parameterIndex);
        if (uncheckedSig == null) {
            uncheckedSig = uncheckedClassLiteralCastFor(argument, args, methodReference, parameterIndex);
        }
        if (uncheckedSig == null) {
            uncheckedSig = uncheckedObjectArgumentCastFor(argument, methodReference, parameterIndex);
        }
        return uncheckedSig;
    }

    private String uncheckedClassLiteralCastFor(
            Instruction argument, List<Instruction> args,
            MethodReference methodReference, int parameterIndex)
    {
        if (argument.getOpcode() != Const.LDC
                || !CLASS_SIGNATURE.equals(argument.getReturnedSignature(classFile, localVariables))) {
            return null;
        }
        String sig = declaredMethodSignature(methodReference);
        if (sig == null || !sig.startsWith("<")) {
            return null;
        }
        List<String> params = SignatureUtil.getParameterSignatures(sig);
        if (parameterIndex < 0 || parameterIndex >= params.size() || containsLambdaArg(args)) {
            return null;
        }
        String param = params.get(parameterIndex);
        if (!param.startsWith("Ljava/lang/Class<T") || !param.endsWith(";>;")) {
            return null;
        }
        String typeVar = param.substring("Ljava/lang/Class<T".length(), param.length() - ";>;".length());
        return hasContravariantSiblingArg(params, args, parameterIndex, methodReference.parameterOffset(), "-T" + typeVar + ";")
                ? CLASS_SIGNATURE : null;
    }

    private static boolean containsLambdaArg(List<Instruction> args)
    {
        for (Instruction arg : args) {
            if (arg.getOpcode() == Const.INVOKEDYNAMIC) {
                return true;
            }
        }
        return false;
    }

    private boolean hasContravariantSiblingArg(
            List<String> params, List<Instruction> args,
            int parameterIndex, int parameterOffset, String contravariantMarker)
    {
        for (int argIdx = 0; argIdx < args.size(); argIdx++) {
            int paramIdx = argIdx + parameterOffset;
            if (paramIdx >= 0 && paramIdx < params.size() && paramIdx != parameterIndex
                    && params.get(paramIdx).contains(contravariantMarker)) {
                String argSig = argumentGenericSignature(args.get(argIdx));
                if (argSig != null && (argSig.contains("<-") || argSig.contains(";-"))) {
                    return true;
                }
            }
        }
        return false;
    }

    private String argumentGenericSignature(Instruction arg)
    {
        String argSig = arg.getReturnedSignature(classFile, localVariables);
        if (argSig != null && (argSig.contains("<-") || argSig.contains(";-"))) {
            return argSig;
        }
        if (arg instanceof ALoad load && this.currentMethod != null) {
            String methodSig = this.currentMethod.getSignature(this.constants);
            String paramSig = methodSig == null ? null : parameterSignatureAtSlot(methodSig, load.getIndex());
            if (paramSig != null) {
                return paramSig;
            }
        }
        return argSig;
    }

    private String parameterSignatureAtSlot(String methodSig, int targetSlot)
    {
        int slot = (this.methodAccessFlags & Const.ACC_STATIC) == 0 ? 1 : 0;
        for (String p : SignatureUtil.getParameterSignatures(methodSig)) {
            if (slot == targetSlot) {
                return p;
            }
            slot += "J".equals(p) || "D".equals(p) ? 2 : 1;
        }
        return null;
    }

    private static boolean declaresMethodTypeParameter(String sig, String name)
    {
        if (!sig.startsWith("<")) {
            return false;
        }
        int end = sig.indexOf('(');
        if (end == -1) {
            return false;
        }
        String header = sig.substring(0, end);
        return header.startsWith("<" + name + ":") || header.contains(";" + name + ":");
    }

    private String uncheckedObjectArgumentCastFor(Instruction argument, MethodReference methodReference, int parameterIndex)
    {
        if (!isDeclaredObjectArgument(argument)) {
            return null;
        }
        String sig = declaredMethodSignature(methodReference);
        if (sig == null || sig.indexOf('(') == -1) {
            return null;
        }
        List<String> params = SignatureUtil.getParameterSignatures(sig);
        if (parameterIndex >= params.size()) {
            return null;
        }
        String param = params.get(parameterIndex);
        if (param.startsWith("T") && param.endsWith(";")) {
            String name = param.substring(1, param.length() - 1);
            // A callee's own method type parameter is independent of any caller type variable with the same name.
            if (declaresMethodTypeParameter(sig, name)) {
                return null;
            }
            if (this.currentCallReceiver != null) {
                return substitutedReceiverTypeArgument(methodReference, name);
            }
            return null;
        }
        return null;
    }

    private boolean isThisReference(Instruction ref)
    {
        if (ref instanceof ALoad load && load.getIndex() == 0
                && (this.methodAccessFlags & Const.ACC_STATIC) == 0) {
            return true;
        }
        return ref.getOpcode() == ByteCodeConstants.OUTERTHIS;
    }

    private boolean isShadowedByMethodTypeParameter(String name)
    {
        if (this.currentMethod == null) {
            return false;
        }
        String sig = this.currentMethod.getSignature(this.constants);
        return sig != null && declaresMethodTypeParameter(sig, name);
    }

    private boolean isDeclaredObjectArgument(Instruction argument)
    {
        if (argument.getOpcode() == Const.ACONST_NULL || argument instanceof CheckCast) {
            return false;
        }
        if (argument instanceof ArrayLoadInstruction) {
            return OBJECT_SIGNATURE.equals(argument.getReturnedSignature(classFile, localVariables));
        }
        if (argument instanceof ALoad load && this.currentMethod != null
                && !this.currentMethod.isLambda(this.constants)) {
            String methodSig = this.currentMethod.getSignature(this.constants);
            String desc = methodSig != null ? methodSig : this.currentMethod.getDescriptor(this.constants);
            return OBJECT_SIGNATURE.equals(parameterSignatureAtSlot(desc, load.getIndex()));
        }
        return false;
    }

    private boolean isTypeVariableDeclaredForCast(String name)
    {
        return isTypeVariableInCurrentMethod(name) || isTypeVariableInEnclosingTypes(name, false);
    }

    private String substitutedReceiverTypeArgument(MethodReference methodReference, String typeParamName)
    {
        if (methodReference.internalClassName() == null || this.currentCallReceiver == null) {
            return null;
        }
        boolean[] fromOwnField = new boolean[1];
        String receiverSig = resolveReceiverSignature(fromOwnField);
        String prefix = "L" + methodReference.internalClassName() + "<";
        if (receiverSig == null || !receiverSig.startsWith(prefix)) {
            return null;
        }
        TypeTypes ownerTypes = typeMaker.makeTypeTypes(methodReference.internalClassName());
        if (ownerTypes == null || ownerTypes.getTypeParameters() == null) {
            return null;
        }
        List<TypeParameter> params = new ArrayList<>();
        for (TypeParameter p : ownerTypes.getTypeParameters()) {
            params.add(p);
        }
        return matchReceiverTypeArg(params, extractTopLevelTypeArgs(receiverSig, prefix), typeParamName, fromOwnField[0]);
    }

    private String resolveReceiverSignature(boolean[] fromOwnField)
    {
        if (this.currentCallReceiver instanceof GetField gf && isThisReference(gf.getObjectref())) {
            ConstantFieldref fieldref = constants.getConstantFieldref(gf.getIndex());
            if (fieldref.getClassIndex() == this.classFile.getThisClassIndex()) {
                ConstantNameAndType nameAndType = constants.getConstantNameAndType(fieldref.getNameAndTypeIndex());
                String fieldSig = ownFieldSignature(
                        constants.getConstantUtf8(nameAndType.getNameIndex()),
                        constants.getConstantUtf8(nameAndType.getSignatureIndex()));
                if (fieldSig != null) {
                    fromOwnField[0] = true;
                    return fieldSig;
                }
            }
        }
        if (this.currentCallReceiver instanceof ALoad load && localVariables != null) {
            LocalVariable lv = localVariables.getLocalVariableWithIndexAndOffset(load.getIndex(), load.getOffset());
            if (lv != null) {
                return lv.getSignature(constants);
            }
        }
        return this.currentCallReceiver.getReturnedSignature(classFile, localVariables);
    }

    private String matchReceiverTypeArg(
            List<TypeParameter> params, List<String> args, String typeParamName, boolean fromOwnField)
    {
        if (args.size() != params.size()) {
            return null;
        }
        for (int i = 0; i < params.size(); i++) {
            if (!typeParamName.equals(params.get(i).getIdentifier())) {
                continue;
            }
            String arg = args.get(i);
            if (arg.startsWith("-T") && arg.endsWith(";")) {
                arg = arg.substring(1);
            }
            if (arg.startsWith("T") && arg.endsWith(";")) {
                String varName = arg.substring(1, arg.length() - 1);
                if ((!fromOwnField || !isShadowedByMethodTypeParameter(varName))
                        && isTypeVariableDeclaredForCast(varName)) {
                    return arg;
                }
            }
        }
        return null;
    }

    private String uncheckedSuperConstructorCastFor(Instruction argument, MethodReference methodReference, int parameterIndex)
    {
        if (!"<init>".equals(methodReference.methodName())
                || methodReference.internalClassName() == null
                || !methodReference.internalClassName().equals(classFile.getSuperClassName())) {
            return null;
        }
        String ctorSignature = declaredMethodSignature(methodReference);
        if (ctorSignature == null || ctorSignature.indexOf('<') == -1) {
            return null;
        }
        List<String> genericParams = SignatureUtil.getParameterSignatures(ctorSignature);
        if (parameterIndex >= genericParams.size()) {
            return null;
        }
        String rawParam = genericParams.get(parameterIndex);
        String substituted = substituteSuperTypeArguments(rawParam, ctorSignature);
        return wildcardToConcreteCastSignature(substituted, argument);
    }

    private String substituteSuperTypeArguments(String signature, String ctorSignature)
    {
        TypeTypes thisTypes = typeMaker.makeTypeTypes(classFile.getThisClassName());
        if (thisTypes == null || thisTypes.getSuperType() == null || thisTypes.getSuperType().getTypeArguments() == null) {
            return signature;
        }
        TypeTypes superTypes = typeMaker.makeTypeTypes(thisTypes.getSuperType().getInternalName());
        if (superTypes == null || superTypes.getTypeParameters() == null) {
            return signature;
        }
        List<TypeParameter> typeParams = new ArrayList<>();
        for (TypeParameter p : superTypes.getTypeParameters()) {
            typeParams.add(p);
        }
        List<String> superArgs = superTypeArgumentSignatures(thisTypes.getSuperType().getInternalName());
        if (superArgs.size() != typeParams.size()) {
            return signature;
        }
        String result = signature;
        for (int i = 0; i < typeParams.size(); i++) {
            String id = typeParams.get(i).getIdentifier();
            if (!declaresMethodTypeParameter(ctorSignature, id)) {
                result = result.replace("T" + id + ";", superArgs.get(i));
            }
        }
        return result;
    }

    private List<String> superTypeArgumentSignatures(String superInternalName)
    {
        var sigAttr = classFile.getAttributeSignature();
        if (sigAttr == null) {
            return List.of();
        }
        return extractTopLevelTypeArgs(sigAttr.getSignature(), "L" + superInternalName + "<");
    }

    private static List<String> extractTopLevelTypeArgs(String signature, String marker)
    {
        int start = signature.indexOf(marker);
        if (start == -1) {
            return List.of();
        }
        int pos = start + marker.length();
        int depth = 1;
        int argStart = pos;
        List<String> args = new ArrayList<>();
        while (pos < signature.length() && depth > 0) {
            char ch = signature.charAt(pos);
            if (ch == '<') {
                depth++;
            } else if (ch == '>') {
                depth--;
                if (depth == 0) {
                    addTrailingTypeArg(args, signature, argStart, pos);
                }
            } else if (depth == 1 && (ch == ';' || ch == '*')) {
                args.add(signature.substring(argStart, pos + 1));
                argStart = pos + 1;
            }
            pos++;
        }
        return args;
    }

    private static void addTrailingTypeArg(List<String> args, String signature, int argStart, int pos)
    {
        if (pos > argStart) {
            args.add(signature.substring(argStart, pos));
        }
    }

    private String explicitFactoryTypeArgument(Invokestatic invokestatic)
    {
        String recorded = this.explicitFactoryTypeArguments.get(invokestatic);
        if (recorded != null) {
            return recorded;
        }
        if (this.currentField != null && this.currentFieldClassFile == this.classFile
                && this.currentField.isStatic() && this.currentField.getValueAndMethod() != null) {
            return factoryTypeArgumentFor(
                    this.currentField.getValueAndMethod().value(),
                    invokestatic,
                    this.currentField.getSignature(constants));
        }
        return null;
    }

    private void recordFactoryTypeArgument(Instruction argument, MethodReference methodReference, int parameterIndex)
    {
        Invokestatic factory = findChainedStaticFactory(argument);
        if (factory == null || methodReference.descriptor() == null) {
            return;
        }
        String signature = declaredMethodSignature(methodReference);
        if (signature == null || signature.indexOf('<') == -1) {
            return;
        }
        List<String> genericParameters = SignatureUtil.getParameterSignatures(signature);
        if (parameterIndex >= genericParameters.size()) {
            return;
        }
        String typeArg = factoryTypeArgumentFor(argument, factory, genericParameters.get(parameterIndex));
        if (typeArg != null) {
            this.explicitFactoryTypeArguments.put(factory, typeArg);
        }
    }

    private String declaredMethodSignature(MethodReference methodReference)
    {
        ClassFile owner = resolveOwner(methodReference);
        Method method = owner == null ? null : findDeclaredMethod(owner, methodReference.methodName(), methodReference.descriptor());
        return method == null ? null : method.getSignature(owner.getConstantPool());
    }

    private static Method findDeclaredMethod(ClassFile owner, String name, String descriptor)
    {
        ConstantPool ownerConstants = owner.getConstantPool();
        for (Method method : owner.getMethods()) {
            if (name.equals(method.getName(ownerConstants))
                    && descriptor.equals(method.getDescriptor(ownerConstants))) {
                return method;
            }
        }
        return null;
    }

    private String factoryTypeArgumentFor(Instruction rootExpression, Invokestatic candidate, String targetSignature)
    {
        if (targetSignature == null || targetSignature.indexOf('<') == -1) {
            return null;
        }
        Invokestatic factory = findChainedStaticFactory(rootExpression);
        if (factory != candidate) {
            return null;
        }
        ConstantCP methodref = constants.getConstantMethodref(factory.getIndex());
        ConstantNameAndType nameAndType = constants.getConstantNameAndType(methodref.getNameAndTypeIndex());
        String internalClassName = constants.getConstantClassName(methodref.getClassIndex());
        String methodName = constants.getConstantUtf8(nameAndType.getNameIndex());
        String descriptor = constants.getConstantUtf8(nameAndType.getSignatureIndex());
        String factorySignature = declaredMethodSignature(new MethodReference(internalClassName, methodName, descriptor));
        if (factorySignature == null || !factorySignature.startsWith("<")) {
            return null;
        }
        MethodTypes factoryTypes = typeMaker.makeMethodTypes(internalClassName, methodName, descriptor);
        if (factoryTypes == null || !(factoryTypes.getTypeParameters() instanceof TypeParameter typeParam)
                || !chainPropagatesTypeParameter(rootExpression, factory, factoryTypes, typeParam.getIdentifier())) {
            return null;
        }
        return singleTypeArgumentOf(targetSignature);
    }

    private boolean chainPropagatesTypeParameter(
            Instruction rootExpression, Invokestatic factory, MethodTypes factoryTypes, String factoryTypeParam)
    {
        ObjectType current = singleGenericTypeArgOwner(factoryTypes.getReturnedType(), factoryTypeParam);
        if (current == null) {
            return false;
        }
        List<InvokeNoStaticInstruction> chain = new ArrayList<>();
        Instruction cursor = rootExpression;
        while (cursor instanceof InvokeNoStaticInstruction call) {
            chain.add(call);
            cursor = call.getObjectref();
        }
        if (cursor != factory) {
            return false;
        }
        for (int i = chain.size() - 1; i >= 0; i--) {
            TypeTypes ownerTypes = typeMaker.makeTypeTypes(current.getInternalName());
            if (ownerTypes == null || !(ownerTypes.getTypeParameters() instanceof TypeParameter ownerParam)) {
                return false;
            }
            InvokeNoStaticInstruction call = chain.get(i);
            ConstantCP callRef = constants.getConstantMethodref(call.getIndex());
            ConstantNameAndType callNat = constants.getConstantNameAndType(callRef.getNameAndTypeIndex());
            MethodTypes callTypes = typeMaker.makeMethodTypes(
                    constants.getConstantClassName(callRef.getClassIndex()),
                    constants.getConstantUtf8(callNat.getNameIndex()),
                    constants.getConstantUtf8(callNat.getSignatureIndex()));
            current = callTypes == null
                    ? null : singleGenericTypeArgOwner(callTypes.getReturnedType(), ownerParam.getIdentifier());
            if (current == null) {
                return false;
            }
        }
        return true;
    }

    private static ObjectType singleGenericTypeArgOwner(Type type, String typeParamName)
    {
        if (type instanceof ObjectType ot
                && ot.getDimension() == 0
                && ot.getTypeArguments() instanceof GenericType arg
                && arg.getDimension() == 0
                && typeParamName.equals(arg.getName())) {
            return ot;
        }
        return null;
    }

    private static Invokestatic findChainedStaticFactory(Instruction expression)
    {
        int chainLength = 0;
        Instruction current = expression;
        while (current instanceof InvokeNoStaticInstruction call) {
            current = call.getObjectref();
            chainLength++;
        }
        if (chainLength > 0 && current instanceof Invokestatic invokestatic && invokestatic.getArgs().isEmpty()) {
            return invokestatic;
        }
        return null;
    }

    private String singleTypeArgumentOf(String signature)
    {
        if (!(typeMaker.makeFromSignature(signature) instanceof ObjectType objectType)
                || !(objectType.getTypeArguments() instanceof TypeArgument argument)
                || hasWildcard(argument)) {
            return null;
        }
        int start = signature.indexOf('<');
        int end = signature.lastIndexOf('>');
        if (start == -1 || end <= start + 1) {
            return null;
        }
        String inner = signature.substring(start + 1, end);
        return inner.indexOf('<') == -1 ? inner : null;
    }

    /**
     * {@code new Wrapper<>((S) this)} in a class {@code Source<T, S extends Source<T, S>>}: the parameter has the type
     * of a type variable, and the compiler does not keep the cast of {@code this} to the one that is bounded by the class.
     *
     * @return the name of the type variable of this class to cast to, or null
     */
    private String selfBoundTypeParameterFor(Instruction argument, MethodReference methodReference, int parameterIndex)
    {
        if ((this.methodAccessFlags & Const.ACC_STATIC) != 0 || !(argument instanceof ALoad load) || load.getIndex() != 0
                || methodReference.internalClassName() == null || methodReference.descriptor() == null) {
            return null;
        }
        MethodTypes called = typeMaker.makeMethodTypes(
                methodReference.internalClassName(), methodReference.methodName(), methodReference.descriptor());
        TypeTypes thisTypes = typeMaker.makeTypeTypes(classFile.getThisClassName());
        if (called == null || thisTypes == null || thisTypes.getTypeParameters() == null
                || called.getParameterTypes() == null || parameterIndex >= called.getParameterTypes().size()
                || !called.getParameterTypes().getList().get(parameterIndex).isGenericType()) {
            return null;
        }
        for (TypeParameter parameter : thisTypes.getTypeParameters()) {
            if (parameter instanceof TypeParameterWithTypeBounds bounded && thisTypes.getThisType().getInternalName().equals(bounded.getTypeBounds().getInternalName())) {
                return bounded.getIdentifier();
            }
        }
        return null;
    }

    private boolean requiresGenericParameterCast(
            Instruction argument, String descriptor, int parameterIndex)
    {
        if (descriptor == null) {
            return false;
        }
        List<String> parameterSignatures = SignatureUtil.getParameterSignatures(descriptor);
        if (parameterIndex >= parameterSignatures.size()) {
            return false;
        }
        String parameterSignature = parameterSignatures.get(parameterIndex);
        String argumentSignature;
        try {
            argumentSignature = argument.getReturnedSignature(classFile, localVariables);
        } catch (UnsupportedOperationException ignored) {
            return false;
        }
        return parameterSignature.charAt(0) == 'T'
                && !parameterSignature.equals(argumentSignature);
    }

    private boolean requiresWildcardErasureCast(
            Instruction argument, String methodName, String descriptor, int parameterIndex)
    {
        if (!StringConstants.INSTANCE_CONSTRUCTOR.equals(methodName) || descriptor == null) {
            return false;
        }
        List<String> parameterSignatures = SignatureUtil.getParameterSignatures(descriptor);
        if (parameterIndex >= parameterSignatures.size()) {
            return false;
        }
        String argumentSignature;
        try {
            argumentSignature = argument.getReturnedSignature(classFile, localVariables);
        } catch (UnsupportedOperationException ignored) {
            return false;
        }
        return argumentSignature != null
                && argumentSignature.contains("<+")
                && parameterSignatures.get(parameterIndex).charAt(0) == 'L';
    }

    /**
     * {@code contentEquals((ReadableByteChannel) channel1, channel2, size)} in a class which also has
     * {@code contentEquals(FileChannel, FileChannel, int)}: without the cast the compiler chooses the overload which
     * takes the type of the argument, and the call is that of the method itself.
     */
    private boolean requiresCastToHideMoreSpecificOverload(
            Instruction argument, MethodReference methodReference, int parameterIndex)
    {
        String descriptor = methodReference.descriptor();
        if (descriptor == null || methodReference.internalClassName() == null || descriptor.indexOf('<') >= 0) {
            return false;
        }
        List<String> parameters = SignatureUtil.getParameterSignatures(descriptor);
        if (parameterIndex >= parameters.size() || !isObjectSignature(parameters.get(parameterIndex))) {
            return false;
        }
        // The type of a variable or of a field is known, the one of an expression may be an estimation
        if (!(argument instanceof ALoad || argument instanceof GetField || argument instanceof GetStatic)) {
            return false;
        }
        String argumentSignature = returnedSignatureOf(argument);
        if (argumentSignature == null || !isReferenceSignature(argumentSignature)) {
            return false;
        }
        String argumentType = referenceTypeName(argumentSignature);
        String parameterType = parameters.get(parameterIndex);
        parameterType = parameterType.substring(1, parameterType.length() - 1);
        if (argumentType.equals(parameterType)) {
            return false;
        }
        ClassFile owner = this.classFile;
        if (!owner.getThisClassName().equals(methodReference.internalClassName())) {
            owner = ClassFileDeserializer.deserialize(this.loader, methodReference.internalClassName());
        }
        return owner != null && hasOverloadMoreSpecificFor(
                owner, methodReference.methodName(), descriptor, parameters, parameterIndex, argumentType, parameterType);
    }

    /**
     * {@code setMaxBytesPerSecond((double) bytes)} in a class which also has {@code setMaxBytesPerSecond(long)}: the
     * widening of the argument is implicit in the byte code, and without the cast the compiler chooses the overload
     * which takes the type of the argument.
     */
    private boolean requiresCastOfWidenedPrimitive(
            Instruction argument, MethodReference methodReference, int parameterIndex)
    {
        String descriptor = methodReference.descriptor();
        if (argument.getOpcode() != ByteCodeConstants.IMPLICITCONVERT || descriptor == null
                || methodReference.internalClassName() == null) {
            return false;
        }
        List<String> parameters = SignatureUtil.getParameterSignatures(descriptor);
        String operandSignature = returnedSignatureOf(((ConvertInstruction) argument).getValue());
        if (parameterIndex >= parameters.size() || operandSignature == null || operandSignature.length() != 1
                || operandSignature.equals(parameters.get(parameterIndex))) {
            return false;
        }
        ClassFile owner = this.classFile;
        if (!owner.getThisClassName().equals(methodReference.internalClassName())) {
            owner = ClassFileDeserializer.deserialize(this.loader, methodReference.internalClassName());
        }
        return owner != null && hasOverloadTaking(owner, methodReference.methodName(), descriptor, parameters.size(),
                parameterIndex, operandSignature);
    }

    private static boolean hasOverloadTaking(
            ClassFile owner, String methodName, String descriptor, int parameterCount, int parameterIndex,
            String parameterSignature)
    {
        ConstantPool ownerConstants = owner.getConstantPool();
        for (Method method : owner.getMethods())
        {
            String candidateDescriptor = method.getDescriptor(ownerConstants);
            if (methodName.equals(method.getName(ownerConstants)) && !descriptor.equals(candidateDescriptor)) {
                List<String> candidate = SignatureUtil.getParameterSignatures(candidateDescriptor);
                if (candidate.size() == parameterCount && parameterSignature.equals(candidate.get(parameterIndex))
                        && sameParametersExcept(SignatureUtil.getParameterSignatures(descriptor), candidate, parameterIndex)) {
                    return true;
                }
            }
        }
        if (!StringConstants.INSTANCE_CONSTRUCTOR.equals(methodName)) {
            for (ClassFile inheritedOwner : owner.getSuperClassAndInterfaces().values()) {
                if (inheritedOwner != null && hasOverloadTaking(
                        inheritedOwner, methodName, descriptor, parameterCount, parameterIndex, parameterSignature)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** @return whether the lists have the same parameters but the one at the index, which the other overload changes */
    private static boolean sameParametersExcept(List<String> parameters, List<String> candidate, int parameterIndex)
    {
        for (int i = 0; i < parameters.size(); i++) {
            if (i != parameterIndex && !parameters.get(i).equals(candidate.get(i))) {
                return false;
            }
        }
        return true;
    }

    /** @return whether the other parameters of the candidate are those of the called method, or are more specific */
    private boolean isAsSpecificExcept(List<String> parameters, List<String> candidate, int parameterIndex)
    {
        for (int i = 0; i < parameters.size(); i++) {
            if (i == parameterIndex || parameters.get(i).equals(candidate.get(i))) {
                continue;
            }
            if (!isObjectSignature(parameters.get(i)) || !isObjectSignature(candidate.get(i))
                    || !isSubtypeOf(candidate.get(i).substring(1, candidate.get(i).length() - 1),
                            parameters.get(i).substring(1, parameters.get(i).length() - 1))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isObjectSignature(String signature)
    {
        return signature.length() > 2 && signature.charAt(0) == 'L' && signature.charAt(signature.length() - 1) == ';';
    }

    private boolean hasOverloadMoreSpecificFor(
            ClassFile owner, String methodName, String descriptor, List<String> parameters, int parameterIndex,
            String argumentType, String parameterType)
    {
        ConstantPool ownerConstants = owner.getConstantPool();
        for (Method method : owner.getMethods())
        {
            if (methodName.equals(method.getName(ownerConstants))
                    && isMoreSpecificOverload(method.getDescriptor(ownerConstants), descriptor, parameters, parameterIndex,
                            argumentType, parameterType)) {
                return true;
            }
        }
        return !StringConstants.INSTANCE_CONSTRUCTOR.equals(methodName)
                && owner.getSuperClassAndInterfaces().values().stream().anyMatch(inheritedOwner -> inheritedOwner != null
                        && hasOverloadMoreSpecificFor(inheritedOwner, methodName, descriptor, parameters, parameterIndex,
                                argumentType, parameterType));
    }

    /** @return whether the other method takes, in the place of the parameter, a type between the argument and the parameter */
    private boolean isMoreSpecificOverload(
            String candidateDescriptor, String descriptor, List<String> parameters, int parameterIndex,
            String argumentType, String parameterType)
    {
        if (descriptor.equals(candidateDescriptor)) {
            return false;
        }
        List<String> candidate = SignatureUtil.getParameterSignatures(candidateDescriptor);
        if (candidate.size() != parameters.size() || !isReferenceSignature(candidate.get(parameterIndex))
                || !isAsSpecificExcept(parameters, candidate, parameterIndex)) {
            return false;
        }
        String candidateType = referenceTypeName(candidate.get(parameterIndex));
        return !candidateType.equals(parameterType) && isSubtypeOf(argumentType, candidateType)
                && isSubtypeOf(candidateType, parameterType);
    }

    private static String referenceTypeName(String signature)
    {
        if (signature.startsWith("[")) {
            return signature;
        }
        String name = signature.substring(1, signature.length() - 1);
        int generic = name.indexOf('<');
        return generic >= 0 ? name.substring(0, generic) : name;
    }

    private boolean isSubtypeOf(String type, String superType)
    {
        if (type.equals(superType) || "java/lang/Object".equals(superType)) {
            return true;
        }
        if (type.startsWith("[") && superType.startsWith("[")) {
            String component = type.substring(1);
            String superComponent = superType.substring(1);
            return isReferenceSignature(component) && isReferenceSignature(superComponent)
                    && isSubtypeOf(referenceTypeName(component), referenceTypeName(superComponent));
        }
        ClassFile classFileOfType = type.equals(this.classFile.getThisClassName()) ? this.classFile
                : ClassFileDeserializer.deserialize(this.loader, type);
        if (classFileOfType == null) {
            return false;
        }
        for (ClassFile parent : classFileOfType.getSuperClassAndInterfaces().values()) {
            if (parent != null && isSubtypeOf(parent.getThisClassName(), superType)) {
                return true;
            }
        }
        return false;
    }

    private boolean requiresNullCast(
            MethodReference methodReference, int parameterIndex)
    {
        String descriptor = methodReference.descriptor();
        if (descriptor == null || descriptor.indexOf('<') >= 0) {
            return false;
        }
        List<String> parameters = SignatureUtil.getParameterSignatures(descriptor);
        if (parameterIndex >= parameters.size()) {
            return false;
        }
        ClassFile owner = this.classFile;
        if (!owner.getThisClassName().equals(methodReference.internalClassName())) {
            owner = ClassFileDeserializer.deserialize(
                    this.loader, methodReference.internalClassName());
        }
        return owner != null && hasAmbiguousOverload(
                owner, methodReference.methodName(), descriptor,
                parameters, parameterIndex);
    }

    /**
     * A lambda or a method reference is a candidate for every parameter which is a functional interface: it needs the
     * type of the parameter when another method of the same name takes another interface in its place, and the same
     * types for the other parameters ({@code AccessController.doPrivileged(PrivilegedAction)} and
     * {@code doPrivileged(PrivilegedExceptionAction)}).
     */
    private boolean requiresFunctionalCast(MethodReference methodReference, int parameterIndex)
    {
        String descriptor = methodReference.descriptor();
        if (descriptor == null || descriptor.indexOf('<') >= 0) {
            return false;
        }
        List<String> parameters = SignatureUtil.getParameterSignatures(descriptor);
        if (parameterIndex >= parameters.size() || !isFunctionalInterface(parameters.get(parameterIndex))) {
            return false;
        }
        ClassFile owner = resolveOwner(methodReference);
        if (owner == null || !hasOverloadWithAnotherInterface(owner, methodReference.methodName(), descriptor, parameters, parameterIndex)) {
            return false;
        }
        return hasNoParameterInItsMethod(parameters.get(parameterIndex))
                || genericFunctionalParameterSignature(owner, methodReference.methodName(), descriptor, parameterIndex) != null;
    }

    private ClassFile resolveOwner(MethodReference methodReference)
    {
        if (methodReference.internalClassName() == null) {
            return null;
        }
        if (this.classFile.getThisClassName().equals(methodReference.internalClassName())) {
            return this.classFile;
        }
        return ClassFileDeserializer.deserialize(this.loader, methodReference.internalClassName());
    }

    private String functionalCastSignature(Instruction argument, MethodReference methodReference, int parameterIndex)
    {
        if (argument.getOpcode() != Const.INVOKEDYNAMIC || methodReference.descriptor() == null) {
            return null;
        }
        List<String> parameters = SignatureUtil.getParameterSignatures(methodReference.descriptor());
        if (parameterIndex >= parameters.size() || hasNoParameterInItsMethod(parameters.get(parameterIndex))) {
            return null;
        }
        ClassFile owner = resolveOwner(methodReference);
        if (owner == null) {
            return null;
        }
        return genericFunctionalParameterSignature(owner, methodReference.methodName(), methodReference.descriptor(), parameterIndex);
    }

    private String genericFunctionalParameterSignature(
            ClassFile owner, String methodName, String descriptor, int parameterIndex)
    {
        Method method = owner.getMethod(methodName, descriptor);
        if (method == null) {
            return null;
        }
        String signature = method.getSignature(owner.getConstantPool());
        if (signature == null || signature.indexOf('<') == -1) {
            return null;
        }
        List<String> genericParameters = SignatureUtil.getParameterSignatures(signature);
        if (parameterIndex >= genericParameters.size()) {
            return null;
        }
        String parameter = genericParameters.get(parameterIndex);
        if (parameter.indexOf('<') == -1) {
            return null;
        }
        BaseTypeArgument typeArguments = typeMaker.makeFromSignature(parameter) instanceof ObjectType ot
                ? ot.getTypeArguments() : null;
        return hasTypeVariable(typeArguments) ? null : parameter;
    }

    private boolean isFunctionalInterface(String signature)
    {
        if (!isInterface(signature)) {
            return false;
        }
        ClassFile type = ClassFileDeserializer.deserialize(this.loader, signature.substring(1, signature.length() - 1));
        if (type == null) {
            return false;
        }
        Set<String> abstractMethods = new HashSet<>();
        collectAbstractMethods(type, abstractMethods);
        return abstractMethods.size() == 1;
    }

    private boolean hasOverloadWithAnotherInterface(
            ClassFile owner, String methodName, String descriptor, List<String> parameters, int parameterIndex)
    {
        ConstantPool ownerConstants = owner.getConstantPool();
        for (Method method : owner.getMethods())
        {
            String candidateDescriptor = method.getDescriptor(ownerConstants);
            if (methodName.equals(method.getName(ownerConstants)) && !descriptor.equals(candidateDescriptor)) {
                List<String> candidate = SignatureUtil.getParameterSignatures(candidateDescriptor);
                if (candidate.size() == parameters.size()
                        && isInterface(candidate.get(parameterIndex))
                        && sameParametersExcept(parameters, candidate, parameterIndex)) {
                    return true;
                }
            }
        }
        if (!StringConstants.INSTANCE_CONSTRUCTOR.equals(methodName)) {
            for (ClassFile inheritedOwner : owner.getSuperClassAndInterfaces().values()) {
                if (inheritedOwner != null && hasOverloadWithAnotherInterface(
                        inheritedOwner, methodName, descriptor, parameters, parameterIndex)) {
                    return true;
                }
            }
        }
        return false;
    }


    /**
     * The cast is written with the erased type, which is raw: a lambda or a method reference which takes parameters
     * could no more be typed ({@code (Function) String::trim} takes an Object), when the one of a functional
     * interface which has no parameter ({@code Supplier}, {@code Callable}, {@code PrivilegedAction}) can.
     */
    private boolean hasNoParameterInItsMethod(String signature)
    {
        if (!isInterface(signature)) {
            return false;
        }
        ClassFile type = ClassFileDeserializer.deserialize(this.loader, signature.substring(1, signature.length() - 1));
        Set<String> abstractMethods = new HashSet<>();
        collectAbstractMethods(type, abstractMethods);
        return abstractMethods.size() == 1 && abstractMethods.iterator().next().contains("()");
    }

    /** The name and the parameters of the abstract methods of an interface, the ones of its super interfaces included */
    private static void collectAbstractMethods(ClassFile type, Set<String> abstractMethods)
    {
        ConstantPool typeConstants = type.getConstantPool();
        for (Method method : type.getMethods()) {
            String name = method.getName(typeConstants);
            if ((method.getAccessFlags() & Const.ACC_ABSTRACT) != 0
                    && !"equals".equals(name) && !"hashCode".equals(name) && !"toString".equals(name)) {
                // (the return type is left out: an interface may override the method with a covariant return type)
                String descriptor = method.getDescriptor(typeConstants);
                abstractMethods.add(name + descriptor.substring(0, descriptor.indexOf(')') + 1));
            }
        }
        for (ClassFile inherited : type.getSuperClassAndInterfaces().values()) {
            if (inherited != null) {
                collectAbstractMethods(inherited, abstractMethods);
            }
        }
    }

    private boolean isInterface(String signature)
    {
        if (signature.charAt(0) != 'L') {
            return false;
        }
        ClassFile type = ClassFileDeserializer.deserialize(this.loader, signature.substring(1, signature.length() - 1));
        return type != null && (type.getAccessFlags() & Const.ACC_INTERFACE) != 0;
    }

    private static boolean hasAmbiguousOverload(
            ClassFile owner, String methodName, String descriptor,
            List<String> parameters, int parameterIndex)
    {
        ConstantPool ownerConstants = owner.getConstantPool();
        for (Method method : owner.getMethods())
        {
            String candidateDescriptor = method.getDescriptor(ownerConstants);
            if (methodName.equals(method.getName(ownerConstants))
                    && !descriptor.equals(candidateDescriptor)
                    && hasAmbiguousParameter(
                            parameters, candidateDescriptor, parameterIndex)) {
                return true;
            }
        }
        if (!StringConstants.INSTANCE_CONSTRUCTOR.equals(methodName)) {
            for (ClassFile inheritedOwner : owner.getSuperClassAndInterfaces().values()) {
                if (inheritedOwner != null && hasAmbiguousOverload(
                        inheritedOwner, methodName, descriptor,
                        parameters, parameterIndex)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean hasAmbiguousParameter(
            List<String> parameters, String candidateDescriptor, int parameterIndex)
    {
        List<String> candidateParameters =
                SignatureUtil.getParameterSignatures(candidateDescriptor);
        return candidateParameters.size() == parameters.size()
                && !candidateParameters.get(parameterIndex).equals(parameters.get(parameterIndex))
                && isReferenceSignature(candidateParameters.get(parameterIndex))
                && isReferenceSignature(parameters.get(parameterIndex));
    }

    private record MethodReference(
            String internalClassName, String methodName, String descriptor,
            int parameterOffset, boolean allowWildcardErasureCast)
    {
        private MethodReference(
                String internalClassName, String methodName, String descriptor) {
            this(internalClassName, methodName, descriptor, 0, true);
        }
    }

    private static String signaturePolymorphicCastSignature(
            ConstantPool constants, int opcode, ConstantCP cmr, ConstantNameAndType cnat)
    {
        if (opcode != Const.INVOKEVIRTUAL) {
            return null;
        }
        String owner = constants.getConstantClassName(cmr.getClassIndex());
        String name = constants.getConstantUtf8(cnat.getNameIndex());
        if (!isPolymorphicReturn(owner, name)) {
            return null;
        }
        String descriptor = constants.getConstantUtf8(cnat.getSignatureIndex());
        String returnSig = SignatureUtil.getMethodReturnedSignature(descriptor);
        if (returnSig != null && returnSig.length() == 1 && !"V".equals(returnSig)) {
            return returnSig;
        }
        return null;
    }

    /**
     * The other methods of these classes, such as compareAndSet or isAccessModeSupported, declare their return type:
     * their result needs no cast.
     */
    private static boolean isPolymorphicReturn(String owner, String name)
    {
        if ("java/lang/invoke/VarHandle".equals(owner)) {
            return name.startsWith("get") || name.startsWith("compareAndExchange");
        }
        return "java/lang/invoke/MethodHandle".equals(owner)
                && ("invoke".equals(name) || "invokeExact".equals(name));
    }

    private static final Map<String, String> PRIMITIVE_WRAPPERS = Map.of("Z", "Boolean", "B", "Byte",
            "C", "Character", "S", "Short", "I", "Integer", "J", "Long", "F", "Float", "D", "Double");

    private static boolean isReferenceSignature(String signature)
    {
        char first = signature.charAt(0);
        return first == 'L' || first == '[' || first == 'T';
    }

    private static final Set<String> NUMERIC_WRAPPERS = Set.of("Ljava/lang/Byte;", "Ljava/lang/Short;", "Ljava/lang/Integer;",
            "Ljava/lang/Long;", "Ljava/lang/Float;", "Ljava/lang/Double;");

    /**
     * Two operands of a conditional operator which are wrappers of two numeric types are unboxed, and the result has
     * the type of the widest: the byte code of the operator which keeps the references has a cast in the source.
     */
    private boolean areDifferentNumericWrappers(Instruction value1, Instruction value2)
    {
        String signature1 = returnedSignatureOf(value1);
        String signature2 = returnedSignatureOf(value2);
        return signature1 != null && signature2 != null && !signature1.equals(signature2)
                && NUMERIC_WRAPPERS.contains(signature1) && NUMERIC_WRAPPERS.contains(signature2);
    }

    private String returnedSignatureOf(Instruction instruction)
    {
        try {
            return instruction.getReturnedSignature(this.classFile, this.localVariables);
        } catch (UnsupportedOperationException ignored) {
            return null;
        }
    }

    private boolean isNameOfALocalVariable(String name)
    {
        return Optional.ofNullable(this.localVariables)
                .map(variables -> IntStream.range(0, variables.size())
                        .anyMatch(i -> name.equals(variables.getLocalVariableAt(i).getName(this.constants))))
                .orElse(false);
    }

    private int writeGetStatic(GetStatic getStatic)
    {
        int lineNumber = getStatic.getLineNumber();

        if (this.firstOffset <= this.previousOffset &&
            getStatic.getOffset() <= this.lastOffset)
        {
            ConstantFieldref cfr = constants.getConstantFieldref(getStatic.getIndex());
            String internalClassName =
                constants.getConstantClassName(cfr.getClassIndex());

            ConstantNameAndType cnat = constants.getConstantNameAndType(
                cfr.getNameAndTypeIndex());
            String descriptor = constants.getConstantUtf8(cnat.getSignatureIndex());
            String constName = constants.getConstantUtf8(cnat.getNameIndex());

            // A local variable of the same name hides the field of the class: 'Map map = LogFactory.map;'
            if (cfr.getClassIndex() != classFile.getThisClassIndex() || isNameOfALocalVariable(constName)
                    || isForwardStaticFieldReference(constName, descriptor))
            {
                this.printer.addNewLinesAndPrefix(lineNumber);

                String className = SignatureUtil.createTypeName(internalClassName);

                int length = SignatureWriter.writeSignature(
                    this.loader, this.printer,
                    this.referenceMap, this.classFile, className);

                if (length > 0)
                {
                    this.printer.print(lineNumber, '.');
                }
            }

            this.printer.printStaticField(
                lineNumber, internalClassName, constName,
                descriptor, this.classFile.getThisClassName());
        }

        return lineNumber;
    }

    private boolean isForwardStaticFieldReference(String name, String descriptor)
    {
        if (this.currentField == null || this.currentFieldClassFile != this.classFile || !this.currentField.isStatic()) {
            return false;
        }
        boolean afterCurrent = false;
        for (Field field : classFile.getFields()) {
            if (field == this.currentField) {
                afterCurrent = true;
            } else if (afterCurrent && field.isStatic()
                    && name.equals(constants.getConstantUtf8(field.getNameIndex()))
                    && descriptor.equals(constants.getConstantUtf8(field.getDescriptorIndex()))) {
                return true;
            }
        }
        return false;
    }

    private int writeOuterThis(GetStatic getStatic)
    {
        int lineNumber = getStatic.getLineNumber();

        if (this.firstOffset <= this.previousOffset &&
            getStatic.getOffset() <= this.lastOffset)
        {
            ConstantFieldref cfr = constants.getConstantFieldref(getStatic.getIndex());

            if (cfr.getClassIndex() != classFile.getThisClassIndex())
            {
                this.printer.addNewLinesAndPrefix(lineNumber);
                int length = SignatureWriter.writeSignature(
                    this.loader, this.printer,
                    this.referenceMap, this.classFile,
                    SignatureUtil.createTypeName(constants.getConstantClassName(cfr.getClassIndex())));

                if (length > 0)
                {
                    this.printer.print(lineNumber, '.');
                }
            }

            ConstantNameAndType cnat = constants.getConstantNameAndType(
                cfr.getNameAndTypeIndex());
            this.printer.printKeyword(
                lineNumber, constants.getConstantUtf8(cnat.getNameIndex()));
        }

        return lineNumber;
    }

    private int writeLcdInstruction(IndexInstruction ii)
    {
        int lineNumber = ii.getLineNumber();

        if (this.firstOffset <= this.previousOffset &&
            ii.getOffset() <= this.lastOffset)
        {
            // Dans les specs, LDC pointe vers une constante du pool. Lors de la
            // declaration d'enumeration, le byte code de la méthode
            // 'Enum.valueOf(Class<T> enumType, String name)' contient une
            // instruction LDC pointant un objet de type 'ConstantClass'.
            Constant cst = constants.get(ii.getIndex());

            if (cst instanceof ConstantClass cc)
            {
                // Exception a la regle
                String signature = SignatureUtil.createTypeName(
                    constants.getConstantUtf8(cc.getNameIndex()));

                this.printer.addNewLinesAndPrefix(lineNumber);
                SignatureWriter.writeSignature(
                    this.loader, this.printer, this.referenceMap,
                    this.classFile, signature);
                this.printer.print('.');
                this.printer.printKeyword("class");
            }
            else
            {
                // Cas général
                this.printer.addNewLinesAndPrefix(lineNumber);
                ConstantValueWriter.write(
                    this.loader, this.printer, this.referenceMap,
                    this.classFile, cst);
            }
        }

        return lineNumber;
    }

    private int writeLoadInstruction(LoadInstruction loadInstruction)
    {
        int lineNumber = loadInstruction.getLineNumber();

        if (this.firstOffset <= this.previousOffset &&
            loadInstruction.getOffset() <= this.lastOffset)
        {
            LocalVariable lv =
                this.localVariables.getLocalVariableWithIndexAndOffset(
                    loadInstruction.getIndex(), loadInstruction.getOffset());

            if (lv == null || lv.getNameIndex() <= 0)
            {
                writeError(lineNumber);
            }
            else
            {
                int nameIndex = lv.getNameIndex();

                if (nameIndex == this.constants.getThisLocalVariableNameIndex())
                {
                    this.printer.printKeyword(
                        lineNumber, constants.getConstantUtf8(lv.getNameIndex()));
                }
                else
                {
                    this.printer.print(
                        lineNumber, constants.getConstantUtf8(lv.getNameIndex()));
                }
            }
        }

        return lineNumber;
    }

    private int writeMultiANewArray(MultiANewArray multiANewArray)
    {
        int lineNumber = multiANewArray.getLineNumber();

        String signature = constants.getConstantClassName(multiANewArray.getIndex());

        int nextOffset = this.previousOffset + 1;

        if (this.firstOffset <= this.previousOffset &&
            nextOffset <= this.lastOffset)
        {
            this.printer.printKeyword(lineNumber, "new");
            this.printer.print(' ');

            SignatureWriter.writeSignature(
                this.loader, this.printer, this.referenceMap, this.classFile,
                SignatureUtil.cutArrayDimensionPrefix(signature));
        }

        List<Instruction> dimensions = multiANewArray.getDimensions();

        for (int i=dimensions.size()-1; i>=0; i--)
        {
            nextOffset = this.previousOffset + 1;

            if (this.firstOffset <= this.previousOffset &&
                nextOffset <= this.lastOffset) {
                this.printer.print(lineNumber, '[');
            }

            lineNumber = visit(dimensions.get(i));

            nextOffset = this.previousOffset + 1;

            if (this.firstOffset <= this.previousOffset &&
                nextOffset <= this.lastOffset) {
                this.printer.print(lineNumber, ']');
            }
        }

        // Affichage des dimensions sans taille
        nextOffset = this.previousOffset + 1;

        if (this.firstOffset <= this.previousOffset &&
            nextOffset <= this.lastOffset)
        {
            int dimensionCount = SignatureUtil.getArrayDimensionCount(signature);
            for (int i=dimensions.size(); i<dimensionCount; i++) {
                this.printer.print(lineNumber, "[]");
            }
        }

        return lineNumber;
    }

    private int writePutStatic(PutStatic putStatic)
    {
        int nextOffset = this.previousOffset + 1;

        if (this.firstOffset <= this.previousOffset &&
            nextOffset <= this.lastOffset)
        {
            int lineNumber = putStatic.getLineNumber();

            ConstantFieldref cfr = constants.getConstantFieldref(putStatic.getIndex());

            if (cfr.getClassIndex() != classFile.getThisClassIndex())
            {
                this.printer.addNewLinesAndPrefix(lineNumber);

                String signature = SignatureUtil.createTypeName(
                    this.constants.getConstantClassName(cfr.getClassIndex()));

                int length = SignatureWriter.writeSignature(
                    this.loader, this.printer,
                    this.referenceMap, this.classFile, signature);

                if (length > 0)
                {
                    this.printer.print(lineNumber, '.');
                }
            }

            ConstantNameAndType cnat =
                constants.getConstantNameAndType(cfr.getNameAndTypeIndex());
            String descriptor = constants.getConstantUtf8(cnat.getSignatureIndex());
            String internalClassName = SignatureUtil.getInternalName(descriptor);
            String constName = constants.getConstantUtf8(cnat.getNameIndex());

            this.printer.printStaticField(
                lineNumber, internalClassName, constName,
                descriptor, this.classFile.getThisClassName());

            this.printer.print(lineNumber, " = ");
        }

        // Est-il necessaire de parenthéser l'expression ?
        // visit(putStatic, putStatic.valueref);
        return visit(putStatic.getValueref());
    }

    private int writeStoreInstruction(StoreInstruction storeInstruction)
    {
        int nextOffset = this.previousOffset + 1;

        if (this.firstOffset <= this.previousOffset &&
            nextOffset <= this.lastOffset)
        {
            int lineNumber = MinLineNumberVisitor.visit(storeInstruction);

            LocalVariable lv =
                this.localVariables.getLocalVariableWithIndexAndOffset(
                    storeInstruction.getIndex(), storeInstruction.getOffset());

            if (lv == null || lv.getNameIndex() <= 0)
            {
                writeError(lineNumber);
            }
            else
            {
                this.printer.print(
                    lineNumber, constants.getConstantUtf8(lv.getNameIndex()));
            }

            this.printer.print(lineNumber, " = ");
            if (lv != null && lv.getNameIndex() > 0) {
                String castSig = wildcardToConcreteCastSignature(
                        lv.getSignature(constants), storeInstruction.getValueref());
                if (castSig != null) {
                    this.printer.print(lineNumber, '(');
                    SignatureWriter.writeSignature(
                            this.loader, this.printer, this.referenceMap, this.classFile, castSig);
                    this.printer.print(lineNumber, ')');
                }
            }
        }

        // Est-il necessaire de parenthéser l'expression ?
        // visit(storeInstruction, storeInstruction.valueref);
        return visit(storeInstruction.getValueref());
    }

    private String wildcardToConcreteCastSignature(String targetSignature, Instruction value)
    {
        String valueSignature = value.getReturnedSignature(classFile, localVariables);
        if (targetSignature == null || valueSignature == null
                || targetSignature.indexOf('<') == -1) {
            return null;
        }
        if (value.getOpcode() == Const.LDC
                && CLASS_SIGNATURE.equals(valueSignature)
                && typeMaker.makeFromSignature(targetSignature) instanceof ObjectType targetType
                && "java/lang/Class".equals(targetType.getInternalName())
                && targetType.getDimension() == 0
                && hasTypeVariable(targetType.getTypeArguments())) {
            return targetSignature;
        }
        if (valueSignature.indexOf('<') == -1) {
            return null;
        }
        return typeMaker.makeFromSignature(targetSignature) instanceof ObjectType targetType
                && typeMaker.makeFromSignature(valueSignature) instanceof ObjectType valueType
                && targetType.getDimension() == valueType.getDimension()
                && targetType.getInternalName().equals(valueType.getInternalName())
                && hasWildcard(valueType.getTypeArguments())
                && !hasWildcard(targetType.getTypeArguments())
                        ? targetSignature : null;
    }

    private int writeExceptionLoad(ExceptionLoad exceptionLoad)
    {
        int lineNumber = exceptionLoad.getLineNumber();
        int nextOffset = this.previousOffset + 1;

        if (this.firstOffset <= this.previousOffset &&
            nextOffset <= this.lastOffset)
        {
            if (exceptionLoad.getExceptionNameIndex() == 0)
            {
                this.printer.printKeyword(lineNumber, "finally");
            }
            else
            {
                LocalVariable lv =
                    this.localVariables.getLocalVariableWithIndexAndOffset(
                        exceptionLoad.getIndex(), exceptionLoad.getOffset());

                if (lv == null || lv.getNameIndex() == 0)
                {
                    writeError(lineNumber);
                }
                else
                {
                    this.printer.print(
                        lineNumber, constants.getConstantUtf8(lv.getNameIndex()));
                }
            }
        }

        return lineNumber;
    }

    private int writeAssignmentInstruction(AssignmentInstruction ai)
    {
        int lineNumber = ai.getLineNumber();
        int previousOffsetBackup = this.previousOffset;

        visit(ai.getValue1());

        this.previousOffset = previousOffsetBackup;
        int nextOffset = this.previousOffset + 1;

        String op = ai.getOperator();
        if (this.firstOffset <= this.previousOffset &&
            nextOffset <= this.lastOffset)
        {
            this.printer.print(lineNumber, ' ');
            this.printer.print(lineNumber, op);
            this.printer.print(lineNumber, ' ');
        }

        /* +=, -=, *=, /=, %=, <<=, >>=, >>>=, &=, |=, ^= */
        if (!op.isEmpty() && Arrays.binarySearch(BIN_OPS, op.charAt(0)) >= 0)
        {
            // Binary operators
            return writeBinaryOperatorParameterInHexaOrBoolean(ai.getOperandPriority(), ai.getValue2());
        }

        return visit(ai.getOperandPriority(), ai.getValue2());
    }

    private int writeConvertInstruction(ConvertInstruction instruction)
    {
        int nextOffset = this.previousOffset + 1;

        if (this.firstOffset <= this.previousOffset &&
            nextOffset <= this.lastOffset)
        {
            int lineNumber = instruction.getLineNumber();

            switch (instruction.getSignature().charAt(0))
            {
            case 'C':
                this.printer.print(lineNumber, '(');
                this.printer.printKeyword("char");
                this.printer.print(')');
                break;
            case 'B':
                this.printer.print(lineNumber, '(');
                this.printer.printKeyword("byte");
                this.printer.print(')');
                break;
            case 'S':
                this.printer.print(lineNumber, '(');
                this.printer.printKeyword("short");
                this.printer.print(')');
                break;
            case 'I':
                this.printer.print(lineNumber, '(');
                this.printer.printKeyword("int");
                this.printer.print(')');
                break;
            case 'J':
                this.printer.print(lineNumber, '(');
                this.printer.printKeyword("long");
                this.printer.print(')');
                break;
            case 'F':
                this.printer.print(lineNumber, '(');
                this.printer.printKeyword("float");
                this.printer.print(')');
                break;
            case 'D':
                this.printer.print(lineNumber, '(');
                this.printer.printKeyword("double");
                this.printer.print(')');
                break;
            }
        }

        return visit(instruction, instruction.getValue());
    }

    /** 'var' needs an initializer with a type, and the variable can be assigned nothing of another anonymous type. */
    private boolean hasInferableInitializer(FastDeclaration fd, LocalVariable lv)
    {
        if (!(fd.getInstruction() instanceof StoreInstruction declaration) || isNullTyped(declaration.getValueref())
            || this.fastNodes == null) {
            return false;
        }
        for (Instruction node : this.fastNodes) {
            if (CheckLocalVariableUsedVisitor.visit(other -> other instanceof StoreInstruction store && store != declaration
                    && store.getIndex() == lv.getIndex(), node)) {
                return false;
            }
        }
        return true;
    }

    /** The null literal, or a conditional made of nothing else, has no type to infer. */
    private static boolean isNullTyped(Instruction value)
    {
        return value instanceof AConstNull
            || value instanceof TernaryOperator ternary && isNullTyped(ternary.getValue1()) && isNullTyped(ternary.getValue2());
    }

    private int writeDeclaration(FastDeclaration fd)
    {
        int lineNumber = MinLineNumberVisitor.visit(fd);

        LocalVariable lv =
            localVariables.getLocalVariableWithIndexAndOffset(
                fd.getLv().getIndex(), fd.getOffset());

        if (lv == null)
        {
            if (fd.getInstruction() == null)
            {
                int nextOffset = this.previousOffset + 1;

                if (this.firstOffset <= this.previousOffset &&
                    nextOffset <= this.lastOffset)
                {
                    writeError(lineNumber);
                }
            }
            else
            {
                lineNumber = visit(fd.getInstruction());
            }
        }
        else
        {
            int nextOffset = this.previousOffset + 1;

            if (this.firstOffset <= this.previousOffset &&
                nextOffset <= this.lastOffset)
            {
                this.printer.addNewLinesAndPrefix(lineNumber);
                String signature =
                    lv.getSignature(constants);
                String internalName =
                        SignatureUtil.getInternalName(signature);
                ClassFile innerClassFile =
                    this.classFile.getInnerClassFile(internalName);

                if (lv.hasFinalFlag())
                {
                    this.printer.printKeyword("final");
                    this.printer.print(' ');
                }

                if (innerClassFile != null &&
                    innerClassFile.getInternalAnonymousClassName() != null)
                {
                    if (this.classFile.getMajorVersion() >= Const.MAJOR_10
                            && declaresOwnMembers(innerClassFile) && hasInferableInitializer(fd, lv))
                    {
                        // Members not inherited can only be reached through
                        // a variable typed with the anonymous class: 'var'.
                        this.printer.printKeyword("var");
                    }
                    else
                    {
                        String internalAnonymousClassSignature =
                                SignatureUtil.createTypeName(innerClassFile.getInternalAnonymousClassName());
                        SignatureWriter.writeSignature(
                            this.loader, this.printer, this.referenceMap,
                            this.classFile, internalAnonymousClassSignature);
                    }
                }
                else
                {
                    SignatureWriter.writeSignature(
                        this.loader, this.printer, this.referenceMap,
                        this.classFile, eraseIfUndeclaredTypeVariable(signature));
                }

                this.printer.print(' ');
            }

            if (fd.getInstruction() == null)
            {
                nextOffset = this.previousOffset + 1;

                if (this.firstOffset <= this.previousOffset &&
                    nextOffset <= this.lastOffset) {
                    this.printer.print(
                        lineNumber, constants.getConstantUtf8(lv.getNameIndex()));
                }
            }
            else
            {
                lineNumber = visit(fd.getInstruction());
            }
        }

        return lineNumber;
    }

    /**
     * Affichage des initialisations de tableaux associees aux instructions
     * 'NEWARRAY' et 'ANEWARRAY' dans les affectations '?Store' et passees
     * en parametres.
     */
    private int writeInitArrayInstruction(InitArrayInstruction iai)
    {
        int lineNumber = iai.getLineNumber();

        // Affichage des valeurs
        int nextOffset = this.previousOffset + 1;

        if (this.firstOffset <= this.previousOffset &&
            nextOffset <= this.lastOffset) {
            this.printer.print(lineNumber, "{");
        }

        List<Instruction> values = iai.getValues();
        final int length = values.size();

        if (length > 0)
        {
            Instruction instruction = values.get(0);

            if (this.firstOffset <= this.previousOffset &&
                nextOffset <= this.lastOffset && lineNumber == instruction.getLineNumber()) {
                this.printer.print(" ");
            }

            lineNumber = visit(instruction);

            for (int i=1; i<length; i++)
            {
                nextOffset = this.previousOffset + 1;

                if (this.firstOffset <= this.previousOffset &&
                    nextOffset <= this.lastOffset) {
                    this.printer.print(lineNumber, ", ");
                }

                lineNumber = visit(values.get(i));
            }
        }

        nextOffset = this.previousOffset + 1;

        if (this.firstOffset <= this.previousOffset &&
            nextOffset <= this.lastOffset) {
            this.printer.print(lineNumber, " }");
        }

        return lineNumber;
    }

    /**
     * Affichage des initialisations de tableaux associees aux instructions
     * 'NEWARRAY' et 'ANEWARRAY' dans les affectations '?Store' et passees
     * en parametres.
     */
    private int writeNewAndInitArrayInstruction(InitArrayInstruction iai)
    {
        int nextOffset = this.previousOffset + 1;

        if (this.firstOffset <= this.previousOffset &&
            nextOffset <= this.lastOffset)
        {
            int lineNumber = iai.getLineNumber();

            // Affichage de l'instruction 'new'
            this.printer.printKeyword(lineNumber, "new");
            this.printer.print(' ');

            if (iai.getNewArray().getOpcode() == Const.NEWARRAY) {
                NewArray na = (NewArray)iai.getNewArray();
                SignatureWriter.writeSignature(
                    this.loader, this.printer,
                    this.referenceMap, this.classFile,
                    SignatureUtil.getSignatureFromType(na.getType()));
            } else if (iai.getNewArray().getOpcode() == Const.ANEWARRAY) {
                ANewArray ana = (ANewArray)iai.getNewArray();
                String signature = constants.getConstantClassName(ana.getIndex());

                if (signature.charAt(0) != '[') {
                    signature = SignatureUtil.createTypeName(signature);
                }

                SignatureWriter.writeSignature(
                    this.loader, this.printer, this.referenceMap,
                    this.classFile, signature);
            }

            this.printer.print(lineNumber, "[] ");
        }

        return writeInitArrayInstruction(iai);
    }

    private int writeSwitchExpression(FastSwitch fs)
    {
        int lineNumber = fs.getLineNumber();
        int nextOffset = this.previousOffset + 1;

        if (this.firstOffset <= this.previousOffset &&
            nextOffset <= this.lastOffset)
        {
            this.printer.printKeyword(lineNumber, "switch");
            this.printer.print(" (");
        }

        Instruction switchTest = resolveSwitchExpressionTest(fs);
        lineNumber = visit(switchTest);

        if (this.firstOffset <= this.previousOffset &&
            fs.getTest().getOffset() <= this.lastOffset)
        {
            this.printer.print(lineNumber, ") {");
        }

        FastSwitch.Pair[] pairs = fs.getPairs();
        if (pairs == null || pairs.length == 0) {
            return lineNumber;
        }

        EnumSwitchNames switchEnumInfo = null;
        if (fs.getOpcode() == FastConstants.SWITCH_ENUM) {
            switchEnumInfo = resolveSwitchEnumInfo(fs);
        }

        List<SwitchCaseGroup> groups = collectSwitchExpressionGroups(fs);
        if (groups.isEmpty()) {
            this.printer.print('}');
            return lineNumber;
        }

        SwitchCaseGroup firstCase = groups.get(0);
        boolean manualCaseIndent = firstCase.data().isBlock();
        boolean autoIndentActive = false;

        if (manualCaseIndent) {
            this.printer.indent();
        }

        for (SwitchCaseGroup group : groups)
        {
            SwitchCaseData data = group.data();

            if (data.isBlock())
            {
                startUnknownLine();
                writeSwitchExpressionCaseLabel(fs, group.labels(), Instruction.UNKNOWN_LINE_NUMBER, switchEnumInfo);
                this.printer.print(" -> {");

                boolean autoIndentForBody = !autoIndentActive;
                boolean manualBodyIndent = autoIndentActive;
                if (manualBodyIndent) {
                    this.printer.indent();
                }

                List<Instruction> instructions = data.instructions();
                for (int i = 0; i < data.resultIndex(); i++)
                {
                    Instruction instruction = instructions.get(i);
                    if (instruction == null) {
                        continue;
                    }
                    autoIndentActive = markAutoIndent(instruction.getLineNumber(), autoIndentActive);
                    visit(instruction);
                    this.printer.print(';');
                }

                Instruction result = data.result();
                if (result != null)
                {
                    autoIndentActive = markAutoIndent(result.getLineNumber(), autoIndentActive);
                    if (result.getOpcode() != Const.ATHROW)
                    {
                        this.printer.printKeyword(result.getLineNumber(), "yield");
                        this.printer.print(' ');
                    }
                    visit(result);
                    this.printer.print(';');
                }

                if (manualBodyIndent || (autoIndentForBody && autoIndentActive)) {
                    this.printer.desindent();
                }

                this.printer.endOfLine();
                this.printer.startOfLine(Instruction.UNKNOWN_LINE_NUMBER);
                this.printer.print('}');
            }
            else
            {
                int caseLineNumber = data.result().getLineNumber();
                autoIndentActive = markAutoIndent(caseLineNumber, autoIndentActive);
                writeSwitchExpressionCaseLabel(fs, group.labels(), caseLineNumber, switchEnumInfo);
                this.printer.print(" -> ");
                lineNumber = visit(data.result());
                this.printer.print(';');
            }
        }

        boolean caseIndentActive = manualCaseIndent || autoIndentActive;
        this.printer.endOfLine();
        if (caseIndentActive) {
            this.printer.desindent();
        }
        this.printer.startOfLine(Instruction.UNKNOWN_LINE_NUMBER);
        this.printer.print('}');
        if (autoIndentActive) {
            this.printer.indent();
        }

        return lineNumber;
    }

    private Instruction resolveSwitchExpressionTest(FastSwitch fs)
    {
        if (fs.getOpcode() != FastConstants.SWITCH_ENUM) {
            return fs.getTest();
        }

        Instruction test = fs.getTest();
        if (test instanceof ArrayLoadInstruction ali && ali.getIndexref() instanceof Invokevirtual iv) {
            return iv.getObjectref();
        }
        if (test instanceof Invokevirtual iv) {
            return iv.getObjectref();
        }

        return test;
    }

    private List<SwitchCaseGroup> collectSwitchExpressionGroups(FastSwitch fs)
    {
        FastSwitch.Pair[] pairs = fs.getPairs();
        List<SwitchCaseGroup> groups = new java.util.ArrayList<>();

        for (FastSwitch.Pair pair : pairs) {
            SwitchCaseData data = toSwitchCaseData(pair);
            if (data == null) {
                continue;
            }
            if (shouldSkipSwitchExpressionCase(fs, data)) {
                continue;
            }

            if (pair.isDefault()) {
                groups.add(new SwitchCaseGroup(new java.util.ArrayList<>(List.of(pair)), data));
                continue;
            }

            if (!mergeIntoPreviousGroup(groups, pair, data)) {
                groups.add(new SwitchCaseGroup(new java.util.ArrayList<>(List.of(pair)), data));
            }
        }

        return groups;
    }

    private static boolean mergeIntoPreviousGroup(List<SwitchCaseGroup> groups, FastSwitch.Pair pair, SwitchCaseData data)
    {
        if (groups.isEmpty()) {
            return false;
        }

        SwitchCaseGroup last = groups.get(groups.size() - 1);
        if (last.isDefault() || last.data().pair().getOffset() != pair.getOffset()) {
            return false;
        }

        last.labels().add(pair);
        SwitchCaseData preferred = selectPreferredSwitchCaseData(last.data(), data);
        if (preferred != last.data()) {
            groups.set(groups.size() - 1, new SwitchCaseGroup(last.labels(), preferred));
        }
        return true;
    }

    private static SwitchCaseData selectPreferredSwitchCaseData(SwitchCaseData current, SwitchCaseData candidate)
    {
        if (candidate == null) {
            return current;
        }
        if (current == null) {
            return candidate;
        }
        if (candidate.isBlock() && !current.isBlock()) {
            return candidate;
        }
        if (!candidate.isBlock() && current.isBlock()) {
            return current;
        }
        if (candidate.instructions().size() > current.instructions().size()) {
            return candidate;
        }
        return current;
    }

    private boolean shouldSkipSwitchExpressionCase(FastSwitch fs, SwitchCaseData data)
    {
        if (!data.pair().isDefault()) {
            return false;
        }
        if (fs.getOpcode() != FastConstants.SWITCH_ENUM) {
            return false;
        }
        if (data.isBlock()) {
            return false;
        }
        return isMatchExceptionThrow(data.result());
    }

    private boolean isMatchExceptionThrow(Instruction instruction)
    {
        if (!(instruction instanceof AThrow athrow)) {
            return false;
        }
        Instruction value = athrow.getValue();
        if (!(value instanceof InvokeNew invokeNew)) {
            return false;
        }
        ConstantCP cmr = constants.getConstantMethodref(invokeNew.getIndex());
        if (cmr == null) {
            return false;
        }
        String internalName = constants.getConstantClassName(cmr.getClassIndex());
        return "java/lang/MatchException".equals(internalName);
    }

    private boolean markAutoIndent(int lineNumber, boolean autoIndentActive)
    {
        if (autoIndentActive || lineNumber == Instruction.UNKNOWN_LINE_NUMBER) {
            return autoIndentActive;
        }
        return lineNumber > this.printer.getPreviousLineNumber();
    }

    private void startUnknownLine()
    {
        this.printer.endOfLine();
        this.printer.startOfLine(Instruction.UNKNOWN_LINE_NUMBER);
    }

    private void writeSwitchExpressionCaseLabel(FastSwitch fs, List<FastSwitch.Pair> labels, int lineNumber, EnumSwitchNames switchEnumInfo)
    {
        if (labels.isEmpty()) {
            return;
        }

        boolean defaultOnly = labels.size() == 1 && labels.get(0).isDefault();

        if (lineNumber == Instruction.UNKNOWN_LINE_NUMBER)
        {
            if (defaultOnly) {
                this.printer.printKeyword("default");
                return;
            }
            this.printer.printKeyword("case");
            this.printer.print(' ');
        }
        else
        {
            if (defaultOnly) {
                this.printer.printKeyword(lineNumber, "default");
                return;
            }
            this.printer.printKeyword(lineNumber, "case");
            this.printer.print(lineNumber, ' ');
        }

        for (int i = 0; i < labels.size(); i++)
        {
            if (i > 0) {
                this.printer.print(", ");
            }
            writeSwitchExpressionCaseValue(fs, labels.get(i), switchEnumInfo);
        }
    }

    private void writeSwitchExpressionCaseValue(FastSwitch fs, FastSwitch.Pair pair, EnumSwitchNames switchEnumInfo)
    {
        switch (fs.getOpcode())
        {
        case FastConstants.SWITCH_ENUM:
            writeSwitchExpressionEnumCase(pair, switchEnumInfo);
            break;
        case FastConstants.SWITCH_STRING:
            Constant cv = constants.getConstantValue(pair.getKey());
            ConstantValueWriter.write(
                this.loader, this.printer, this.referenceMap,
                this.classFile, cv);
            break;
        default:
            if (fs.getPatternSelector() != null)
            {
                PatternSwitchLabelWriter.write(
                    this.loader, this.printer, this.referenceMap, this.classFile,
                    fs.getPatternSelector(), pair.getKey(), guard -> visit(guard));
                break;
            }
            String signature = fs.getTest().getReturnedSignature(
                this.classFile, this.localVariables);
            char type = signature == null ? 'X' : signature.charAt(0);

            if (type == 'C')
            {
                String escapedString =
                    StringUtil.escapeCharAndAppendApostrophe((char)pair.getKey());
                this.printer.printString(
                    escapedString, this.classFile.getThisClassName());
            }
            else
            {
                this.printer.printNumeric(String.valueOf(pair.getKey()));
            }
        }
    }

    private void writeSwitchExpressionEnumCase(FastSwitch.Pair pair, EnumSwitchNames switchEnumInfo)
    {
        String value = switchEnumInfo.nameForKey(pair.getKey());

        if (value == null)
        {
            this.printer.startOfError();
            this.printer.print("???");
            this.printer.endOfError();
            return;
        }

        String enumDescriptor = SignatureUtil.createTypeName(switchEnumInfo.internalEnumName());
        this.printer.printStaticField(
            switchEnumInfo.internalEnumName(), value,
            enumDescriptor, this.classFile.getThisClassName());
    }

    private EnumSwitchNames resolveSwitchEnumInfo(FastSwitch fs)
    {
        Instruction test = fs.getTest();
        ClassFile owner = this.classFile;

        if (test instanceof ArrayLoadInstruction ali)
        {
            // Pre-JDK 21 javac, and ECJ: a compiler-generated switch-map table lookup.
            Invokevirtual iv = (Invokevirtual)ali.getIndexref();
            return EnumSwitchNameResolver.fromSwitchMap(
                owner, EnumSwitchNameResolver.switchMapKey(owner, ali),
                EnumSwitchNameResolver.internalEnumName(owner, iv));
        }

        // JDK 21+ javac: switches directly on the ordinal value, no switch-map table.
        return EnumSwitchNameResolver.fromOrdinal(
            owner, EnumSwitchNameResolver.internalEnumName(owner, (Invokevirtual)test));
    }

    private static SwitchCaseData toSwitchCaseData(FastSwitch.Pair pair)
    {
        List<Instruction> instructions = pair.getInstructions();
        if (instructions == null || instructions.isEmpty()) {
            return null;
        }

        int lastIndex = instructions.size() - 1;
        if (lastIndex < 0) {
            return null;
        }

        Instruction last = instructions.get(lastIndex);
        if (last instanceof FastInstruction fi && fi.getOpcode() == FastConstants.GOTO_BREAK) {
            lastIndex--;
        }
        if (lastIndex < 0) {
            return null;
        }

        return new SwitchCaseData(pair, instructions, lastIndex);
    }

    private record SwitchCaseData(FastSwitch.Pair pair, List<Instruction> instructions, int resultIndex) {
        Instruction result() {
            return instructions.get(resultIndex);
        }

        boolean isBlock() {
            return resultIndex > 0;
        }
    }

    private static final class SwitchCaseGroup {
        private final List<FastSwitch.Pair> labels;
        private final SwitchCaseData data;

        private SwitchCaseGroup(List<FastSwitch.Pair> labels, SwitchCaseData data) {
            this.labels = labels;
            this.data = data;
        }

        private List<FastSwitch.Pair> labels() {
            return labels;
        }

        private SwitchCaseData data() {
            return data;
        }

        private boolean isDefault() {
            return labels.size() == 1 && labels.get(0).isDefault();
        }
    }

    @Override
    public void visit(TypeArguments arguments) {
        printTokensForList(arguments, ", ");
    }

    @Override
    public void visit(WildcardExtendsTypeArgument argument) {
        this.printer.print("? extends ");

        BaseType type = argument.type();

        type.accept(this);
    }

    @Override
    public void visit(ObjectType type) {
        Type zeroDimType = type.getDimension() == 0 ? type : type.createType(0);
        SignatureWriter.writeSignature(loader, printer, referenceMap, classFile, zeroDimType.getDescriptor());

        if (this.classFile.getMajorVersion() >= Const.MAJOR_1_5) {
            BaseTypeArgument typeArguments = type.getTypeArguments();

            if (typeArguments != null) {
                visitTypeArgumentList(typeArguments);
            }
        }

        visitDimension(type.getDimension());
    }

    @Override
    public void visit(InnerObjectType type) {
        visit((ObjectType) type);
    }

    protected void visitTypeArgumentList(BaseTypeArgument arguments) {
        if (arguments != null) {
            this.printer.print('<');
            if (this.classFile.getMajorVersion() < Const.MAJOR_9) {
                arguments.accept(this);
            }
            this.printer.print('>');
        }
    }

    protected void visitDimension(int dimension) {
        for (int i = 0; i < dimension; i++) {
            this.printer.print("[]");
        }
    }

    @Override
    public void visit(WildcardSuperTypeArgument argument) {
        this.printer.print("? super ");

        BaseType type = argument.type();

        type.accept(this);
    }

    @Override
    public void visit(GenericType type) {
        this.printer.print(type.getName());
        visitDimension(type.getDimension());
    }

    @Override
    public void visit(WildcardTypeArgument type) {
        this.printer.print('?');
    }

    protected <T extends TypeArgumentVisitable> void printTokensForList(List<T> list, String separator) {
        for (Iterator<T> it = list.iterator(); it.hasNext();) {
            it.next().accept(this);
            if (it.hasNext()) {
                this.printer.print(separator);
            }
        }
    }

    @Override
    public void visit(Types types) {}
}
