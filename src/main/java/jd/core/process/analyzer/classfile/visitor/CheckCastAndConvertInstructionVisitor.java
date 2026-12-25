/*******************************************************************************
 * Copyright (C) 2007-2019 Emmanuel Dupuy GPLv3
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
 ******************************************************************************/
package jd.core.process.analyzer.classfile.visitor;

import org.apache.bcel.classfile.ConstantCP;
import org.apache.bcel.Const;
import org.apache.bcel.classfile.ConstantFieldref;
import org.apache.bcel.classfile.ConstantClass;
import org.apache.bcel.classfile.ConstantNameAndType;
import org.apache.bcel.classfile.Signature;
import org.jd.core.v1.model.javasyntax.type.BaseType;
import org.jd.core.v1.model.javasyntax.type.BaseTypeArgument;
import org.jd.core.v1.model.javasyntax.type.GenericType;
import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.model.javasyntax.type.Type;
import org.jd.core.v1.model.javasyntax.type.TypeArgument;
import org.jd.core.v1.model.javasyntax.type.WildcardExtendsTypeArgument;
import org.jd.core.v1.model.javasyntax.type.WildcardSuperTypeArgument;
import org.jd.core.v1.model.javasyntax.type.WildcardTypeArgument;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker.MethodTypes;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jd.core.model.classfile.ClassFile;
import jd.core.model.classfile.ConstantPool;
import jd.core.process.deserializer.ClassFileDeserializer;
import jd.core.model.classfile.Field;
import jd.core.model.classfile.LocalVariable;
import jd.core.model.classfile.LocalVariables;
import jd.core.model.classfile.Method;
import jd.core.model.instruction.bytecode.ByteCodeConstants;
import jd.core.model.instruction.bytecode.instruction.ALoad;
import jd.core.model.instruction.bytecode.instruction.ANewArray;
import jd.core.model.instruction.bytecode.instruction.AThrow;
import jd.core.model.instruction.bytecode.instruction.ArrayInstruction;
import jd.core.model.instruction.bytecode.instruction.AssertInstruction;
import jd.core.model.instruction.bytecode.instruction.BinaryOperatorInstruction;
import jd.core.model.instruction.bytecode.instruction.CheckCast;
import jd.core.model.instruction.bytecode.instruction.ComplexConditionalBranchInstruction;
import jd.core.model.instruction.bytecode.instruction.ConvertInstruction;
import jd.core.model.instruction.bytecode.instruction.IConst;
import jd.core.model.instruction.bytecode.instruction.IfCmp;
import jd.core.model.instruction.bytecode.instruction.IfInstruction;
import jd.core.model.instruction.bytecode.instruction.IncInstruction;
import jd.core.model.instruction.bytecode.instruction.InitArrayInstruction;
import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.bytecode.instruction.InvokeInstruction;
import jd.core.model.instruction.bytecode.instruction.InvokeNoStaticInstruction;
import jd.core.model.instruction.bytecode.instruction.Ldc;
import jd.core.model.instruction.bytecode.instruction.MultiANewArray;
import jd.core.model.instruction.bytecode.instruction.NewArray;
import jd.core.model.instruction.bytecode.instruction.PutField;
import jd.core.model.instruction.bytecode.instruction.StoreInstruction;
import jd.core.model.instruction.bytecode.instruction.Switch;
import jd.core.model.instruction.bytecode.instruction.TernaryOperator;
import jd.core.model.instruction.bytecode.instruction.UnaryOperatorInstruction;
import jd.core.model.instruction.bytecode.instruction.attribute.ObjectrefAttribute;
import jd.core.model.instruction.bytecode.instruction.attribute.ValuerefAttribute;
import jd.core.process.analyzer.instruction.bytecode.util.ByteCodeUtil;
import jd.core.util.SignatureUtil;

/*
 * Elimine les doubles casts et ajoute des casts devant les constantes
 * numeriques si necessaire.
 */
public final class CheckCastAndConvertInstructionVisitor
{
    /** 'TT;' alone, as a type argument or as the component of an array */
    private static final Pattern TYPE_VARIABLE = Pattern.compile("(?<![^<;*+\\-\\[])T([^;<>:]+);");

    private CheckCastAndConvertInstructionVisitor() {
    }

    private static void visit(ClassFile classFile, Method method,
            Instruction instruction)
    {
        LocalVariables localVariables = method.getLocalVariables();
        switch (instruction.getOpcode())
        {
        case ByteCodeConstants.ARRAYSTORE,
             Const.ARRAYLENGTH,
             Const.AASTORE:
            visit(classFile, method, ((ArrayInstruction)instruction).getArrayref());
            break;
        case ByteCodeConstants.ASSERT:
            {
                AssertInstruction ai = (AssertInstruction)instruction;
                visit(classFile, method, ai.getTest());
                if (ai.getMsg() != null) {
                    visit(classFile, method, ai.getMsg());
                }
            }
            break;
        case Const.ATHROW:
                Instruction valueref = ((AThrow)instruction).getValueref();
                Signature signature = method.getAttributeSignature();
                if (signature != null && signature.getSignature().indexOf('^') != -1) {
                    TypeMaker typeMaker = new TypeMaker(classFile.getLoader());
                    MethodTypes methodTypes = typeMaker.makeMethodTypes(classFile.getThisClassName(), method.getName(classFile.getConstantPool()), signature.getSignature());
                    BaseType exceptionTypes = methodTypes.getExceptionTypes();
                    if (exceptionTypes != null && exceptionTypes.size() == 1) {
                        Type exceptionType = exceptionTypes.getFirst();
                        String expressionSignature = valueref.getReturnedSignature(classFile, localVariables);
                        Type expressionType = typeMaker.makeFromSignature(expressionSignature);
                        if (exceptionType.isGenericType() && !exceptionType.equals(expressionType)) {
                            String exceptionSignature = exceptionType.getDescriptor();
                            int descriptorIndex = classFile.getConstantPool().addConstantUtf8('T' + exceptionSignature + ';');
                            ValuerefAttribute valuerefAttribute = (ValuerefAttribute) instruction;
                            addOrUpdateCast(localVariables, classFile, valuerefAttribute, descriptorIndex);
                        }
                    }
                }
                visit(classFile, method, valueref);
            break;
        case ByteCodeConstants.UNARYOP:
            visit(classFile, method, ((UnaryOperatorInstruction)instruction).getValue());
            break;
        case ByteCodeConstants.BINARYOP,
             ByteCodeConstants.ASSIGNMENT:
            {
                BinaryOperatorInstruction boi =
                    (BinaryOperatorInstruction)instruction;
                visit(classFile, method, boi.getValue1());
                visit(classFile, method, boi.getValue2());
            }
            break;
        case ByteCodeConstants.TERNARYOP:
            TernaryOperator ternary = (TernaryOperator) instruction;
            visit(classFile, method, ternary.getTest());
            visit(classFile, method, ternary.getValue1());
            visit(classFile, method, ternary.getValue2());
            break;
        case Const.CHECKCAST:
            {
                CheckCast cc = (CheckCast)instruction;
                if (cc.getObjectref() instanceof CheckCast inner && !inner.isBridge())
                {
                    // The lambda which is cast to a functional interface and to Serializable is a serializable lambda
                    if (inner.getObjectref().getOpcode() == Const.INVOKEDYNAMIC
                        && "java/io/Serializable".equals(classFile.getConstantPool().getConstantClassName(inner.getIndex())))
                    {
                        cc.setIntersectionMarker("java/io/Serializable");
                    }
                    cc.setObjectref(inner.getObjectref());
                }
                visit(classFile, method, cc.getObjectref());
            }
            break;
        case ByteCodeConstants.STORE,
             Const.ASTORE,
             Const.ISTORE:
                StoreInstruction si = (StoreInstruction)instruction;
                LocalVariable lv = localVariables.getLocalVariableWithIndexAndOffset(si.getIndex(), si.getOffset());
                if (lv != null) {
                    addOrUpdateCast(localVariables, classFile, si, lv.getSignatureIndex());
                }
                visit(classFile, method, si.getValueref());
            break;
        case ByteCodeConstants.DUPSTORE,
             ByteCodeConstants.TERNARYOPSTORE,
             Const.GETFIELD,
             Const.INSTANCEOF,
             Const.MONITORENTER,
             Const.MONITOREXIT,
             Const.POP:
            visit(classFile, method, ((ObjectrefAttribute)instruction).getObjectref());
            break;
        case ByteCodeConstants.CONVERT,
             ByteCodeConstants.IMPLICITCONVERT:
            visit(classFile, method, ((ConvertInstruction)instruction).getValue());
            break;
        case ByteCodeConstants.IFCMP:
            {
                IfCmp ifCmp = (IfCmp)instruction;
                visit(classFile, method, ifCmp.getValue1());
                visit(classFile, method, ifCmp.getValue2());
            }
            break;
        case ByteCodeConstants.IF,
             ByteCodeConstants.IFXNULL:
            visit(classFile, method, ((IfInstruction)instruction).getValue());
            break;
        case ByteCodeConstants.COMPLEXIF:
            {
                visit(classFile, method, ((ComplexConditionalBranchInstruction)instruction).getInstructions());
            }
            break;
        case Const.INVOKEINTERFACE,
             Const.INVOKESPECIAL,
             Const.INVOKEVIRTUAL:
            {
                visit(classFile, method, ((InvokeNoStaticInstruction)instruction).getObjectref());
            }
            // intended fall through
        case Const.INVOKESTATIC,
             ByteCodeConstants.INVOKENEW:
            {
                List<String> parameterSignatures =
                    ((InvokeInstruction)instruction).
                        getListOfParameterSignatures(classFile.getConstantPool());

                if (parameterSignatures != null)
                {
                    List<Instruction> args =
                        ((InvokeInstruction)instruction).getArgs();
                    int i = parameterSignatures.size();
                    int j = args.size();

                    while (i-- > 0 && j-- > 0)
                    {
                        Instruction arg = args.get(j);

                        if (ByteCodeUtil.isLoadIntValue(arg.getOpcode()))
                        {
                            String argSignature = ((IConst)arg).getSignature();
                            String parameterSignature = parameterSignatures.get(i);

                            if (!parameterSignature.equals(argSignature))
                            {
                                // Types differents
                                int argBitFields =
                                        SignatureUtil.createArgOrReturnBitFields(argSignature);
                                int paramBitFields =
                                        SignatureUtil.createTypesBitField(parameterSignature);

                                if ((argBitFields|paramBitFields) == 0)
                                {
                                    // Ajout d'une instruction cast si les types
                                    // sont differents
                                    args.set(j, new ConvertInstruction(
                                        ByteCodeConstants.CONVERT,
                                        arg.getOffset()-1, arg.getLineNumber(),
                                        arg, parameterSignature));
                                }
                            } else if (SignatureUtil.isByteOrShortSignature(parameterSignature))
                            {
                                // Ajout d'une instruction cast pour les
                                // parametres numeriques de type byte ou short
                                args.set(j, new ConvertInstruction(
                                    ByteCodeConstants.CONVERT,
                                    arg.getOffset()-1, arg.getLineNumber(),
                                    arg, parameterSignature));
                            }
                            else
                            {
                                visit(classFile, method, arg);
                            }
                        }
                        else
                        {
                            visit(classFile, method, arg);
                        }
                    }
                }
            }
            break;
        case Const.LOOKUPSWITCH, Const.TABLESWITCH:
            visit(classFile, method, ((Switch)instruction).getKey());
            break;
        case Const.MULTIANEWARRAY:
            {
                visit(classFile, method, ((MultiANewArray)instruction).getDimensions());
            }
            break;
        case Const.NEWARRAY:
            visit(classFile, method, ((NewArray)instruction).getDimension());
            break;
        case Const.ANEWARRAY:
            visit(classFile, method, ((ANewArray)instruction).getDimension());
            break;
        case Const.PUTFIELD:
            {
                PutField putField = (PutField)instruction;
                ConstantFieldref cfr = classFile.getConstantPool().getConstantFieldref(putField.getIndex());
                ConstantNameAndType cnat = classFile.getConstantPool().getConstantNameAndType(cfr.getNameAndTypeIndex());
                Field field = classFile.getField(cnat.getNameIndex(), cnat.getSignatureIndex());
                if (field != null && !isOutOfScope(classFile, method, putField, field.getSignatureIndex())) {
                    addOrUpdateCast(localVariables, classFile, putField, field.getSignatureIndex());
                }
                visit(classFile, method, putField.getObjectref());
                visit(classFile, method, putField.getValueref());
            }
            break;
        case Const.PUTSTATIC, ByteCodeConstants.XRETURN:
            visit(classFile, method, ((ValuerefAttribute)instruction).getValueref());
            break;
        case ByteCodeConstants.PREINC,
             ByteCodeConstants.POSTINC:
            visit(classFile, method, ((IncInstruction)instruction).getValue());
            break;
        case ByteCodeConstants.INITARRAY,
             ByteCodeConstants.NEWANDINITARRAY:
            {
                InitArrayInstruction iai = (InitArrayInstruction)instruction;
                visit(classFile, method, iai.getNewArray());
                if (iai.getValues() != null) {
                    visit(classFile, method, iai.getValues());
                }
            }
            break;
        case Const.ACONST_NULL,
             ByteCodeConstants.ARRAYLOAD,
             ByteCodeConstants.LOAD,
             Const.ALOAD,
             Const.ILOAD,
             Const.BIPUSH,
             ByteCodeConstants.ICONST,
             ByteCodeConstants.LCONST,
             ByteCodeConstants.FCONST,
             ByteCodeConstants.DCONST,
             ByteCodeConstants.DUPLOAD,
             Const.GETSTATIC,
             ByteCodeConstants.OUTERTHIS,
             Const.GOTO,
             Const.IINC,
             Const.JSR,
             Const.LDC,
             Const.LDC2_W,
             Const.NEW,
             Const.NOP,
             Const.SIPUSH,
             Const.RET,
             Const.RETURN,
             Const.INVOKEDYNAMIC,
             ByteCodeConstants.EXCEPTIONLOAD,
             ByteCodeConstants.RETURNADDRESSLOAD:
            break;
        default:
            System.err.println(
                    "Can not check cast and convert instruction in " +
                    instruction.getClass().getName() +
                    ", opcode=" + instruction.getOpcode());
        }
    }

    public static void visit(ClassFile classFile, Method method,
        List<Instruction> instructions)
    {
        for (int i=instructions.size()-1; i>=0; --i)
        {
            visit(classFile, method, instructions.get(i));
        }
    }

    /**
     * The call returns a type variable of the type of the value which it is made on, and this value has a wildcard in
     * the place of the type variable: the type of the result is a capture of the wildcard, not the type variable of the
     * same name of the method which returns it. The cast is not in the byte code, as the type variable is erased.
     */
    private static boolean isResultOfAWildcard(ClassFile classFile, LocalVariables localVariables, Instruction valueref)
    {
        if (!(valueref instanceof InvokeNoStaticInstruction invoke)) {
            return false;
        }
        String result = valueref.getReturnedSignature(classFile, localVariables);
        if (result != null && result.indexOf('^') != -1) {
            // 'TT;^TE;': the exceptions which the method throws follow its result
            result = result.substring(0, result.indexOf('^'));
        }
        String receiver = invoke.getObjectref().getReturnedSignature(classFile, localVariables);
        if (result == null || receiver == null || result.charAt(0) != 'T' || receiver.charAt(0) != 'L') {
            return false;
        }
        ConstantPool constants = classFile.getConstantPool();
        String owner = constants.getConstantClassName(constants.getConstantMethodref(invoke.getIndex()).getClassIndex());
        int start = receiver.indexOf('<');
        if (start == -1 || !receiver.substring(1, start).equals(owner)) {
            return false;
        }
        ClassFile ownerClass = ClassFileDeserializer.deserialize(classFile.getLoader(), owner);
        Signature ownerSignature = ownerClass == null ? null : ownerClass.getAttributeSignature();
        if (ownerSignature == null) {
            return false;
        }
        int position = typeParameterNames(ownerSignature.getSignature()).indexOf(result.substring(1, result.length() - 1));
        List<String> arguments = typeArguments(receiver.substring(start + 1));
        // (a wildcard which has an upper bound, '? extends T', gives a result which is a T)
        return position >= 0 && position < arguments.size() && "*-".indexOf(arguments.get(position).charAt(0)) != -1;
    }

    /** 'Ljava/util/Map<TK;TV;>;' gives 'TK;', 'TV;' */
    static List<String> typeArguments(String signature)
    {
        List<String> arguments = new ArrayList<>();
        int index = 0;
        while (index < signature.length() && signature.charAt(index) != '>') {
            int end = index;
            while ("+-".indexOf(signature.charAt(end)) != -1) {
                end++;
            }
            end = signature.charAt(end) == '*' ? end + 1 : endOfType(signature, end);
            arguments.add(signature.substring(index, end));
            index = end;
        }
        return arguments;
    }

    /** '<K:Ljava/lang/Object;V::Ljava/lang/Comparable<TV;>;>Ljava/lang/Object;' gives 'K', 'V' */
    static List<String> typeParameterNames(String signature)
    {
        List<String> names = new ArrayList<>();
        if (signature.isEmpty() || signature.charAt(0) != '<') {
            return names;
        }
        int index = 1;
        while (signature.charAt(index) != '>') {
            int colon = signature.indexOf(':', index);
            names.add(signature.substring(index, colon));
            index = colon;
            // the bounds: ':' followed by a type, or by nothing when the class bound is missing
            while (signature.charAt(index) == ':') {
                index++;
                if (signature.charAt(index) != ':') {
                    index = endOfType(signature, index);
                }
            }
        }
        return names;
    }

    /** The index after the type which starts at the index: 'TT;', 'Ljava/util/List<TT;>;', '[I' */
    static int endOfType(String signature, int start)
    {
        int index = start;
        while (signature.charAt(index) == '[') {
            index++;
        }
        if (signature.charAt(index) != 'L' && signature.charAt(index) != 'T') {
            return index + 1;
        }
        int depth = 0;
        while (depth > 0 || signature.charAt(index) != ';') {
            if (signature.charAt(index) == '<') {
                depth++;
            } else if (signature.charAt(index) == '>') {
                depth--;
            }
            index++;
        }
        return index + 1;
    }

    public static void addOrUpdateCast(
            LocalVariables localVariables, ClassFile classFile,
            ValuerefAttribute valuerefAttribute, int descriptorIndex) {
        Instruction valueref = valuerefAttribute.getValueref();
        if (valueref instanceof TernaryOperator ternaryOperator) {
            ternaryOperator.setValue1(addOrUpdateInstructionCast(
                    localVariables, classFile, ternaryOperator.getValue1(), descriptorIndex));
            ternaryOperator.setValue2(addOrUpdateInstructionCast(
                    localVariables, classFile, ternaryOperator.getValue2(), descriptorIndex));
            return;
        }
        String expressionSignature = valueref.getReturnedSignature(classFile, localVariables);
        String signature = classFile.getConstantPool().getConstantUtf8(descriptorIndex);
        TypeMaker typeMaker = new TypeMaker(classFile.getLoader());
        Type receiverType = typeMaker.makeFromSignature(signature);
        if (valueref instanceof CheckCast cc) {
            String castSignature = cc.getReturnedSignature(classFile, localVariables);
            Type castType = typeMaker.makeFromSignature(castSignature);
            if (castType.isObjectType()
                    && receiverType.isGenericType()
                    && receiverType.getDimension() == castType.getDimension()) {
                cc.setIndex(descriptorIndex);
            }
        } else if (expressionSignature != null) {
            Type expressionType = typeMaker.makeFromSignature(expressionSignature);
            if (receiverType.isGenericType()
                && (!expressionType.isGenericType() || isResultOfAWildcard(classFile, localVariables, valueref) ||
                        valueref instanceof ALoad && !expressionType.equals(receiverType))) {
                valuerefAttribute.setValueref(new CheckCast(
                        Const.CHECKCAST, valuerefAttribute.getOffset(),
                        valuerefAttribute.getLineNumber(), descriptorIndex, valueref));
            }
            if (receiverType.isObjectType() && expressionType != null && expressionType.isObjectType()) {
                ObjectType otLeft = (ObjectType) receiverType;
                ObjectType otRight = (ObjectType) expressionType;
                BaseTypeArgument typeArgsLeft = otLeft.getTypeArguments();
                BaseTypeArgument typeArgsRight = otRight.getTypeArguments();
                if (typeArgsLeft instanceof ObjectType
                        && typeArgsRight instanceof GenericType
                        && hasClassLiteralArgument(classFile, valueref)) {
                    int rawDescriptorIndex = classFile.getConstantPool().addConstantUtf8(
                            receiverType.getDescriptor());
                    valuerefAttribute.setValueref(new CheckCast(
                            Const.CHECKCAST, valuerefAttribute.getOffset(),
                            valuerefAttribute.getLineNumber(), rawDescriptorIndex, valueref));
                }
                if (!typeMaker.isRawTypeAssignable(otLeft, otRight)) {
                    return;
                }
                // The type arguments of another class do not match by position: take the ones it gives to the target
                boolean sameClass = otLeft.getInternalName().equals(otRight.getInternalName());
                if (!sameClass) {
                    String inherited = asSupertype(classFile, expressionSignature, otLeft.getInternalName());
                    // (only a value with an unbounded wildcard needs them)
                    if (inherited != null && inherited.indexOf('*') != -1
                            && typeMaker.makeFromSignature(inherited) instanceof ObjectType supertype) {
                        typeArgsRight = supertype.getTypeArguments();
                        sameClass = true;
                    }
                }
                if (typeArgsRight instanceof WildcardTypeArgument
                     && (typeArgsLeft instanceof ObjectType || sameClass && typeArgsLeft instanceof GenericType)
                 || typeArgsLeft instanceof GenericType
                     && (typeArgsRight instanceof WildcardExtendsTypeArgument
                      || typeArgsRight instanceof WildcardSuperTypeArgument)) {
                    Instruction value = valueref;
                    if (typeArgsLeft instanceof GenericType left && needsBridge(typeArgsRight, left.getName(), classFile, localVariables, valueref)) {
                        // The bounds of the variable are unknown: (List<T>) (List<?>) numbers()
                        int unbounded = classFile.getConstantPool().addConstantUtf8(
                                "[".repeat(otLeft.getDimension()) + 'L' + otLeft.getInternalName() + "<*>;");
                        value = newBridgeCast(valuerefAttribute, unbounded, valueref);
                    }
                    valuerefAttribute.setValueref(new CheckCast(
                            Const.CHECKCAST, valuerefAttribute.getOffset(),
                            valuerefAttribute.getLineNumber(), descriptorIndex, value));
                }
                if (typeArgsLeft != null && typeArgsLeft.isTypeArgumentList()
                && typeArgsRight != null && typeArgsRight.isTypeArgumentList()) {
                    int count = Math.min(typeArgsLeft.getTypeArgumentList().size(), typeArgsRight.getTypeArgumentList().size());
                    for (int j = 0; j < count; j++) {
                        TypeArgument typeArgumentLeft = typeArgsLeft.getTypeArgumentList().get(j);
                        TypeArgument typeArgumentRight = typeArgsRight.getTypeArgumentList().get(j);
                        if (typeArgumentLeft instanceof GenericType
                                && typeArgumentRight instanceof WildcardExtendsTypeArgument
                         || sameClass && typeArgumentRight instanceof WildcardTypeArgument
                                && (typeArgumentLeft instanceof ObjectType || typeArgumentLeft instanceof GenericType)) {
                            Instruction value = valueref;
                            if (typeArgumentRight instanceof WildcardTypeArgument
                                    && !isDirectCastLegal(typeArgsLeft, typeArgsRight)) {
                                // (Map<K, String>) (Map<?, ?>) map
                                int unbounded = classFile.getConstantPool().addConstantUtf8(
                                        unboundedSignature(signature, count));
                                value = newBridgeCast(valuerefAttribute, unbounded, valueref);
                            }
                            valuerefAttribute.setValueref(new CheckCast(
                                    Const.CHECKCAST, valuerefAttribute.getOffset(),
                                    valuerefAttribute.getLineNumber(), descriptorIndex, value));
                            break;
                        }
                    }
                }
            }
        }
    }

    /**
     * 'Ljava/util/ArrayList<*>;' as a 'java/util/List' gives 'Ljava/util/List<*>;'.
     *
     * @return null if the class does not inherit from the other one with type arguments, or cannot be loaded
     */
    private static String asSupertype(ClassFile classFile, String signature, String internalName)
    {
        int start = signature.indexOf('<');
        if (signature.charAt(0) != 'L' || signature.indexOf(">.") != -1) {
            return null;
        }
        String name = signature.substring(1, start == -1 ? signature.length() - 1 : start);
        if (name.equals(internalName)) {
            return signature;
        }
        ClassFile type = start == -1 ? null : ClassFileDeserializer.deserialize(classFile.getLoader(), name);
        Signature attribute = type == null ? null : type.getAttributeSignature();
        if (attribute == null) {
            return null;
        }
        String declaration = attribute.getSignature();
        List<String> parameters = typeParameterNames(declaration);
        List<String> arguments = typeArguments(signature.substring(start + 1));
        // the superclass and the interfaces follow the type parameters
        int index = parameters.isEmpty() ? 0 : endOfTypeParameters(declaration);
        while (index < declaration.length()) {
            int end = endOfType(declaration, index);
            String substituted = substitute(declaration.substring(index, end), parameters, arguments);
            String inherited = substituted == null ? null : asSupertype(classFile, substituted, internalName);
            if (inherited != null) {
                return inherited;
            }
            index = end;
        }
        return null;
    }

    /** The index after the '>' which closes the type parameters at the start of the signature of a class */
    private static int endOfTypeParameters(String signature)
    {
        int depth = 0;
        int index = 0;
        do {
            if (signature.charAt(index) == '<') {
                depth++;
            } else if (signature.charAt(index) == '>') {
                depth--;
            }
            index++;
        } while (depth > 0);
        return index;
    }

    /**
     * 'Ljava/util/List<TE;>;' with E = '*' gives 'Ljava/util/List<*>;'.
     *
     * @return null if a wildcard would take a place which is not a type argument, as in 'Values<[TE;>'
     */
    private static String substitute(String supertype, List<String> parameters, List<String> arguments)
    {
        Matcher variable = TYPE_VARIABLE.matcher(supertype);
        StringBuilder result = new StringBuilder();
        while (variable.find()) {
            int position = parameters.indexOf(variable.group(1));
            String argument = position >= 0 && position < arguments.size() ? arguments.get(position) : variable.group();
            if ("*+-".indexOf(argument.charAt(0)) != -1 && "<;*".indexOf(supertype.charAt(variable.start() - 1)) == -1) {
                return null;
            }
            variable.appendReplacement(result, Matcher.quoteReplacement(argument));
        }
        return variable.appendTail(result).toString();
    }

    private static CheckCast newBridgeCast(ValuerefAttribute valuerefAttribute, int unbounded, Instruction value)
    {
        CheckCast bridge = new CheckCast(Const.CHECKCAST, valuerefAttribute.getOffset(),
                valuerefAttribute.getLineNumber(), unbounded, value);
        bridge.setBridge();
        return bridge;
    }

    /** Every type argument of the value is the one of the target, or may be it because it is unbounded. */
    private static boolean isDirectCastLegal(BaseTypeArgument target, BaseTypeArgument value)
    {
        int count = Math.min(target.getTypeArgumentList().size(), value.getTypeArgumentList().size());
        for (int i = 0; i < count; i++) {
            TypeArgument argument = value.getTypeArgumentList().get(i);
            if (!(argument instanceof WildcardTypeArgument) && !argument.equals(target.getTypeArgumentList().get(i))) {
                return false;
            }
        }
        return true;
    }

    /** 'La/Outer<TT;>.Inner<TK;TV;>;' gives 'La/Outer<TT;>.Inner<**>;': the enclosing type keeps its arguments */
    private static String unboundedSignature(String signature, int count)
    {
        // back from the '>' of '>;' to the '<' which it closes
        int index = signature.length() - 2;
        int depth = 1;
        while (depth > 0) {
            index--;
            if (signature.charAt(index) == '>') {
                depth++;
            } else if (signature.charAt(index) == '<') {
                depth--;
            }
        }
        return signature.substring(0, index) + '<' + "*".repeat(count) + ">;";
    }

    /** The type of the field has a type variable of the class, which a static method can not name in a cast. */
    private static boolean isOutOfScope(ClassFile classFile, Method method, PutField putField, int fieldSignatureIndex)
    {
        if ((method.getAccessFlags() & Const.ACC_STATIC) == 0) {
            return false;
        }
        // A lambda of an instance method which does not use 'this' is static too: it can name the variables of
        // the class if its receiver is given them
        if ((method.getAccessFlags() & Const.ACC_SYNTHETIC) != 0) {
            String receiver = putField.getObjectref().getReturnedSignature(classFile, method.getLocalVariables());
            if (receiver != null && receiver.indexOf('<') != -1) {
                return false;
            }
        }
        Signature signature = method.getAttributeSignature();
        List<String> declared = signature == null ? List.of() : typeParameterNames(signature.getSignature());
        Matcher variable = TYPE_VARIABLE.matcher(classFile.getConstantPool().getConstantUtf8(fieldSignatureIndex));
        while (variable.find()) {
            if (!declared.contains(variable.group(1))) {
                return true;
            }
        }
        return false;
    }

    /**
     * A bounded wildcard is cast to a type variable through the unbounded wildcard, unless it is bounded by
     * that very variable: a variable of the same name declared by another class is not the same.
     */
    private static boolean needsBridge(BaseTypeArgument wildcard, String variable, ClassFile classFile,
            LocalVariables localVariables, Instruction value)
    {
        TypeArgument bound = null;
        if (wildcard instanceof WildcardExtendsTypeArgument extendsBound) {
            bound = extendsBound.type();
        } else if (wildcard instanceof WildcardSuperTypeArgument superBound) {
            bound = superBound.type();
        }
        if (bound == null) {
            return false;
        }
        return !(bound instanceof GenericType generic && generic.getName().equals(variable) && !isForeignCall(classFile, localVariables, value, variable));
    }

    /** The call is on another class, or on a receiver whose type arguments are given: its type variables are not ours. */
    private static boolean isForeignCall(ClassFile classFile, LocalVariables localVariables, Instruction value, String variable)
    {
        if (!(value instanceof InvokeNoStaticInstruction call)) {
            return value instanceof InvokeInstruction;
        }
        ConstantPool constants = classFile.getConstantPool();
        if (!classFile.getThisClassName().equals(
            constants.getConstantClassName(constants.getConstantMethodref(call.getIndex()).getClassIndex()))) {
            return true;
        }
        if (declaresTypeParameter(classFile, call, variable)) {
            return true;
        }
        String receiver = call.getObjectref().getReturnedSignature(classFile, localVariables);
        if (receiver == null || receiver.indexOf('<') == -1) {
            return false;
        }
        return new TypeMaker(classFile.getLoader()).makeFromSignature(receiver) instanceof ObjectType type
            && type.getTypeArguments() != null && !(type.getTypeArguments() instanceof GenericType);
    }

    /** The called method declares a type variable of that name itself: it hides the one of the class. */
    private static boolean declaresTypeParameter(ClassFile classFile, InvokeInstruction call, String variable)
    {
        ConstantPool constants = classFile.getConstantPool();
        ConstantCP methodref = constants.getConstantMethodref(call.getIndex());
        ConstantNameAndType nameAndType = constants.getConstantNameAndType(methodref.getNameAndTypeIndex());
        var types = new TypeMaker(classFile.getLoader()).makeMethodTypes(constants.getConstantClassName(methodref.getClassIndex()),
            constants.getConstantUtf8(nameAndType.getNameIndex()), constants.getConstantUtf8(nameAndType.getSignatureIndex()));
        if (types == null || types.getTypeParameters() == null) {
            return false;
        }
        for (var parameter : types.getTypeParameters()) {
            if (parameter.getIdentifier().equals(variable)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasClassLiteralArgument(ClassFile classFile, Instruction instruction)
    {
        if (!(instruction instanceof InvokeInstruction invocation)) {
            return false;
        }
        for (Instruction argument : invocation.getArgs()) {
            if (argument instanceof Ldc ldc
                    && classFile.getConstantPool().get(ldc.getIndex()) instanceof ConstantClass) {
                return true;
            }
        }
        return false;
    }

    private static Instruction addOrUpdateInstructionCast(
            LocalVariables localVariables, ClassFile classFile,
            Instruction instruction, int descriptorIndex)
    {
        ValuerefAttribute attribute = new ValuerefAttribute() {
            private Instruction value = instruction;

            @Override public Instruction getValueref() { return value; }
            @Override public void setValueref(Instruction value) { this.value = value; }
            @Override public int getOffset() { return instruction.getOffset(); }
            @Override public int getLineNumber() { return instruction.getLineNumber(); }
        };
        addOrUpdateCast(localVariables, classFile, attribute, descriptorIndex);
        return attribute.getValueref();
    }

}
