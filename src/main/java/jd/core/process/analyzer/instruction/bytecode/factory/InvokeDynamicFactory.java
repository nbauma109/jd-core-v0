/*******************************************************************************
 * Copyright (c) 2022 Nicolas Baumann (@nbauma109)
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
package jd.core.process.analyzer.instruction.bytecode.factory;

import org.apache.bcel.Const;
import org.apache.bcel.classfile.BootstrapMethod;
import org.apache.bcel.classfile.BootstrapMethods;
import org.apache.bcel.classfile.ConstantCP;
import org.apache.bcel.classfile.ConstantInvokeDynamic;
import org.apache.bcel.classfile.ConstantMethodHandle;
import org.apache.bcel.classfile.ConstantMethodType;
import org.apache.bcel.classfile.ConstantNameAndType;
import org.apache.bcel.classfile.ConstantString;
import org.apache.bcel.generic.Type;
import org.jd.core.v1.model.javasyntax.expression.ObjectTypeReferenceExpression;
import org.jd.core.v1.model.javasyntax.type.BaseType;
import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker.MethodTypes;
import org.jd.core.v1.util.StringConstants;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

import static org.apache.bcel.Const.ACC_PRIVATE;
import static org.apache.bcel.Const.ACC_SYNTHETIC;

import jd.core.model.classfile.ClassFile;
import jd.core.model.classfile.ConstantPool;
import jd.core.model.classfile.LocalVariables;
import jd.core.util.SignatureUtil;
import jd.core.model.instruction.bytecode.instruction.IndexInstruction;
import jd.core.model.classfile.LocalVariable;
import jd.core.model.classfile.Method;
import jd.core.model.instruction.bytecode.instruction.ArrayReference;
import jd.core.model.instruction.bytecode.instruction.ALoad;
import jd.core.model.instruction.bytecode.instruction.ConstructorReference;
import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.bytecode.instruction.DupLoad;
import jd.core.model.instruction.bytecode.instruction.DupStore;
import jd.core.model.instruction.bytecode.instruction.IConst;
import jd.core.model.instruction.bytecode.instruction.ILoad;
import jd.core.model.instruction.bytecode.instruction.Invokestatic;
import jd.core.model.instruction.bytecode.instruction.Invokevirtual;
import jd.core.model.instruction.bytecode.instruction.LambdaInstruction;
import jd.core.model.instruction.bytecode.instruction.LoadInstruction;
import jd.core.model.instruction.bytecode.instruction.PatternSwitchSelector;
import jd.core.model.instruction.bytecode.instruction.MethodReference;
import jd.core.model.instruction.bytecode.instruction.Pop;
import jd.core.model.instruction.bytecode.instruction.StaticMethodReference;
import jd.core.process.analyzer.classfile.ClassFileAnalyzer;
import jd.core.process.writer.PatternSwitchLabelWriter;
import jd.core.process.analyzer.instruction.bytecode.util.ByteCodeUtil;
import jd.core.process.analyzer.util.StringConcatenationUtil;

public class InvokeDynamicFactory implements InstructionFactory
{
    @Override
    public int create(
            ClassFile classFile, Method method, List<Instruction> list,
            List<Instruction> listForAnalyze,
            Deque<Instruction> stack, byte[] code, int offset,
            int lineNumber, boolean[] jumps)
    {
        ConstantPool constants = classFile.getConstantPool();
        // Remove previous 'getClass(); pop' null check if it was discarded by POP
        if (!listForAnalyze.isEmpty() && !list.isEmpty()) {
            Instruction lastInstruction = listForAnalyze.get(listForAnalyze.size() - 1);
            Instruction lastStatement = list.get(list.size() - 1);

            if (lastInstruction instanceof Invokevirtual mie
                    && lastStatement instanceof Pop pop
                    && pop.getObjectref() == mie) {
                ConstantCP mieRef = constants.getConstantMethodref(mie.getIndex());
                ConstantNameAndType mieNameAndType = constants.getConstantNameAndType(mieRef.getNameAndTypeIndex());
                String mieName = constants.getConstantUtf8(mieNameAndType.getNameIndex());
                String mieDesc = constants.getConstantUtf8(mieNameAndType.getSignatureIndex());
                if ("getClass".equals(mieName) && "()Ljava/lang/Class;".equals(mieDesc)) {
                    listForAnalyze.remove(listForAnalyze.size() - 1);
                    list.remove(list.size() - 1);
                }
            }
        }

        final int opcode = code[offset] & 255;
        final int index = (code[offset+1] & 255) << 8 | code[offset+2] & 255;

        TypeMaker typeMaker = new TypeMaker(classFile.getLoader());

        ConstantInvokeDynamic cid = constants.getConstantInvokeDynamic(index);
        ConstantNameAndType indyCnat = constants.getConstantNameAndType(cid.getNameAndTypeIndex());
        String indyMethodName = constants.getConstantUtf8(indyCnat.getNameIndex());
        String indyDescriptor = constants.getConstantUtf8(indyCnat.getSignatureIndex());

        MethodTypes indyMethodTypes = typeMaker.makeMethodTypes(classFile.getThisClassName(), indyMethodName, indyDescriptor);
        BootstrapMethods attributeBootstrapMethods = classFile.getAttributeBootstrapMethods();
        List<Instruction> indyParameters = extractParametersFromStack(stack, indyMethodTypes.getParameterTypes());
        BootstrapMethod bootstrapMethod = attributeBootstrapMethods.getBootstrapMethods()[cid.getClassIndex()];
        int[] bootstrapArguments = bootstrapMethod.getBootstrapArguments();
//        BaseType parameterTypes = indyMethodTypes.getParameterTypes();
        setConstantTypes(indyDescriptor, indyParameters);

        if ("makeConcatWithConstants".equals(indyMethodName)) {
            ConstantString constantString = (ConstantString) constants.getConstantValue(bootstrapArguments[0]);
            String recipe = constants.getConstantUtf8(constantString.getStringIndex());

            LocalVariables localVariables = method.getLocalVariables();
            StringConcatenationUtil.enter(classFile, localVariables, offset, lineNumber, bootstrapArguments, 1);
            try {
                stack.push(StringConcatenationUtil.create(recipe, indyParameters));
            } finally {
                StringConcatenationUtil.exit();
            }
            return Const.getNoOfOperands(opcode);
        }

        if ("makeConcat".equals(indyMethodName)) {
            LocalVariables localVariables = method.getLocalVariables();
            StringConcatenationUtil.enter(classFile, localVariables, offset, lineNumber);
            try {
                stack.push(StringConcatenationUtil.create(indyParameters));
            } finally {
                StringConcatenationUtil.exit();
            }
            return Const.getNoOfOperands(opcode);
        }

        if (("typeSwitch".equals(indyMethodName) || "enumSwitch".equals(indyMethodName))
                && hasSupportedLabels(classFile, bootstrapArguments)
                && indyParameters != null && indyParameters.size() == 2 && indyParameters.get(0) instanceof ALoad selector) {
            // Switch on patterns: the arguments of the bootstrap method are the labels
            int restartIndexVariable = indyParameters.get(1) instanceof LoadInstruction restart ? restart.getIndex() : -1;
            PatternSwitchSelector patternSelector = new PatternSwitchSelector(
                selector, bootstrapArguments, "enumSwitch".equals(indyMethodName), restartIndexVariable);
            collectLabelTypes(classFile, bootstrapArguments, patternSelector);
            stack.push(patternSelector);
            return Const.getNoOfOperands(opcode);
        }

        ConstantMethodType cmt0 = constants.getConstantMethodType(bootstrapArguments[0]);
        String descriptor0 = constants.getConstantUtf8(cmt0.getDescriptorIndex());
        TypeMaker.MethodTypes methodTypes0 = typeMaker.makeMethodTypes(classFile.getThisClassName(), null, descriptor0);
        int parameterCount = Optional.ofNullable(methodTypes0.getParameterTypes()).map(BaseType::size).orElse(0);
        ConstantMethodHandle constantMethodHandle1 = constants.getConstantMethodHandle(bootstrapArguments[1]);

        ConstantCP cmr1 = constants.getConstantMethodref(constantMethodHandle1.getReferenceIndex());
        String typeName = constants.getConstantClassName(cmr1.getClassIndex());
        ConstantNameAndType cnat1 = constants.getConstantNameAndType(cmr1.getNameAndTypeIndex());
        String name1 = constants.getConstantUtf8(cnat1.getNameIndex());
        String descriptor1 = constants.getConstantUtf8(cnat1.getSignatureIndex());
        String internalTypeName = classFile.getInternalClassName();


        boolean arrayRef = false;
        Method lambdaMethod = null;
        if (typeName.equals(internalTypeName.substring(1,  internalTypeName.length() - 1))) {
            for (Method methodDeclaration : classFile.getMethods()) {
                String methodName = constants.getConstantUtf8(methodDeclaration.getNameIndex());
                String methodDesc = constants.getConstantUtf8(methodDeclaration.getDescriptorIndex());
                if ((methodDeclaration.getAccessFlags() & (ACC_SYNTHETIC|ACC_PRIVATE)) == (ACC_SYNTHETIC|ACC_PRIVATE) && methodName.equals(name1) && methodDesc.equals(descriptor1)) {
                    if (indyParameters == null && ByteCodeUtil.getArrayRefIndex(methodDeclaration.getCode())) {
                        arrayRef = true;
                        break;
                    }
                    lambdaMethod = methodDeclaration;
                }
            }
        }

        if (lambdaMethod != null && lambdaMethod.isLambda(constants)) {
            bindEnclosingInstanceParameter(classFile, method, lambdaMethod, indyParameters);
            nameCapturedParameters(constants, method, lambdaMethod, indyParameters);
            ClassFileAnalyzer.preAnalyzeSingleMethod(classFile, classFile.getVariableNameGenerator(), -1, lambdaMethod);
            ClassFileAnalyzer.analyzeSingleMethod(null, classFile, null, lambdaMethod);
            LocalVariables localVariables = lambdaMethod.getLocalVariables();
            List<String> localVariableNames = localVariables == null ? Collections.emptyList() : localVariables.getFormalParameterNames(constants);
            ClassFileAnalyzer.postAnalyzeSingleMethod(classFile, lambdaMethod);
            List<String> lambdaParameterNames = prepareLambdaParameterNames(localVariableNames, parameterCount);
            LambdaInstruction lambda = new LambdaInstruction(opcode, offset+1, lineNumber, lambdaParameterNames, indyMethodTypes.getReturnedType(), lambdaMethod, classFile);
            if (indyParameters != null) {
                lambda.setCapturedArguments(indyParameters);
            }
            method.getLambdas().add(lambda);
            stack.push(lambda);
            return Const.getNoOfOperands(opcode);
        }

        if (indyParameters == null) {
            // Create static method reference
            ObjectType ot = typeMaker.makeFromInternalTypeName(typeName);

            if (arrayRef) {
                String arrayDescriptor = descriptor1.replace("(I)", "");
                ObjectType type = typeMaker.makeFromDescriptor(arrayDescriptor);
                stack.push(new ArrayReference(opcode, offset, lineNumber, type, arrayDescriptor));
            } else if (StringConstants.INSTANCE_CONSTRUCTOR.equals(name1)) {
                stack.push(new ConstructorReference(opcode, offset, lineNumber, ot, descriptor1));
            } else {
                stack.push(new StaticMethodReference(opcode, offset, lineNumber, new ObjectTypeReferenceExpression(lineNumber, ot), typeName, name1, descriptor1));
            }

            return Const.getNoOfOperands(opcode);
        }

        // Create method reference
        removeReceiverNullCheck(constants, list, listForAnalyze, indyParameters);
        stack.push(new MethodReference(opcode, offset, lineNumber, indyParameters, typeName, name1, descriptor1));

        return Const.getNoOfOperands(opcode);
    }

    /**
     * ECJ gives no local variable table entry to the captured arguments of a lambda: they take the names of the
     * captured variables, which the body of the lambda is written with.
     */
    private static void nameCapturedParameters(ConstantPool constants, Method method, Method lambdaMethod,
            List<Instruction> capturedArguments) {
        LocalVariables enclosing = method.getLocalVariables();
        // Without any entry, an instance method would also miss the entry of 'this'
        if (enclosing == null || capturedArguments == null
                || lambdaMethod.getLocalVariables() == null && !lambdaMethod.isStatic()) {
            return;
        }
        List<String> signatures = SignatureUtil.getParameterSignatures(
                constants.getConstantUtf8(lambdaMethod.getDescriptorIndex()));
        // An instance lambda captures 'this' first, which is not one of its parameters
        int first = lambdaMethod.isStatic() ? 0 : 1;
        int slot = first;
        for (int i = first; i < capturedArguments.size(); i++) {
            String signature = signatures.get(i - first);
            nameCapturedParameter(constants, enclosing, lambdaMethod, capturedArguments.get(i), signature, slot);
            slot += "J".equals(signature) || "D".equals(signature) ? 2 : 1;
        }
    }

    private static void nameCapturedParameter(ConstantPool constants, LocalVariables enclosing, Method lambdaMethod,
            Instruction capturedArgument, String signature, int slot) {
        LocalVariables parameters = lambdaMethod.getLocalVariables();
        if (!(capturedArgument instanceof IndexInstruction load)
                || parameters != null && parameters.getLocalVariableWithIndexAndOffset(slot, 0) != null) {
            return;
        }
        LocalVariable captured = enclosing.getLocalVariableWithIndexAndOffset(load.getIndex(), load.getOffset());
        if (captured == null) {
            return;
        }
        if (parameters == null) {
            parameters = new LocalVariables();
            lambdaMethod.setLocalVariables(parameters);
        }
        parameters.add(new LocalVariable(0, lambdaMethod.getCode().length, captured.getNameIndex(),
                constants.addConstantUtf8(signature), slot));
    }

    /**
     * Removes the null check 'Objects.requireNonNull(receiver)' that javac 9+ generates before the method reference
     * 'receiver::name': only if the receiver of the method reference is the very value that is checked.
     */
    private static void removeReceiverNullCheck(ConstantPool constants, List<Instruction> list,
            List<Instruction> listForAnalyze, List<Instruction> receivers)
    {
        // The statements may all be removed already: the 'getClass()' call of javac 8 is removed above
        if (!listForAnalyze.isEmpty() && receivers.get(0) instanceof DupLoad receiver
            && isReceiverNullCheck(constants, listForAnalyze.get(listForAnalyze.size() - 1), receiver.getDupStore()))
        {
            listForAnalyze.remove(listForAnalyze.size() - 1);
            list.remove(list.size() - 1);
        }
    }

    private static boolean isReceiverNullCheck(ConstantPool constants, Instruction instruction, DupStore receiver)
    {
        return instruction instanceof Invokestatic invokestatic && isRequireNonNull(constants, invokestatic)
            && invokestatic.getArgs().get(0) instanceof DupLoad checked && checked.getDupStore() == receiver;
    }

    /** Objects.requireNonNull(Object): the descriptor gives its only argument. */
    private static boolean isRequireNonNull(ConstantPool constants, Invokestatic invokestatic)
    {
        ConstantCP methodref = constants.getConstantMethodref(invokestatic.getIndex());
        ConstantNameAndType nameAndType = constants.getConstantNameAndType(methodref.getNameAndTypeIndex());
        return "java/util/Objects.requireNonNull(Ljava/lang/Object;)Ljava/lang/Object;".equals(
            constants.getConstantClassName(methodref.getClassIndex()) + '.' + constants.getConstantUtf8(nameAndType.getNameIndex())
            + constants.getConstantUtf8(nameAndType.getSignatureIndex()));
    }

    /** Labels that are classes, strings or integers; qualified enum constants are dynamic constants. */
    private static void collectLabelTypes(ClassFile classFile, int[] labels, PatternSwitchSelector selector)
    {
        ConstantPool constants = classFile.getConstantPool();
        for (int label : labels)
        {
            if (constants.get(label).getTag() == Const.CONSTANT_Class) {
                selector.getReferencedTypes().add(constants.getConstantClassName(label));
            } else if (constants.get(label).getTag() == Const.CONSTANT_Dynamic) {
                String[] enumConstant = PatternSwitchLabelWriter.decodeEnumConstant(classFile, label);
                if (enumConstant.length > 0) {
                    selector.getReferencedTypes().add(enumConstant[0]);
                }
            }
        }
    }

    private static boolean hasSupportedLabels(ClassFile classFile, int[] labels)
    {
        ConstantPool constants = classFile.getConstantPool();
        for (int label : labels)
        {
            int tag = constants.get(label).getTag();
            boolean enumConstant = tag == Const.CONSTANT_Dynamic
                && PatternSwitchLabelWriter.decodeEnumConstant(classFile, label).length > 0;
            if (tag != Const.CONSTANT_Class && tag != Const.CONSTANT_String && tag != Const.CONSTANT_Integer && !enumConstant) {
                return false;
            }
        }
        return true;
    }

    private static void bindEnclosingInstanceParameter(ClassFile classFile, Method enclosingMethod,
            Method lambdaMethod, List<Instruction> arguments) {
        ConstantPool constants = classFile.getConstantPool();
        if (arguments == null || arguments.isEmpty() || !(arguments.get(0) instanceof ALoad load)
                || load.getIndex() != 1 || !classFile.isAInnerClass() || classFile.isStatic()
                || classFile.getInternalAnonymousClassName() != null
                || enclosingMethod.getNameIndex() != constants.getInstanceConstructorIndex()
                || (lambdaMethod.getAccessFlags() & Const.ACC_STATIC) == 0) {
            return;
        }
        String enclosingParameter = "(" + classFile.getOuterClass().getInternalClassName();
        if (constants.getConstantUtf8(enclosingMethod.getDescriptorIndex()).startsWith(enclosingParameter)
                && constants.getConstantUtf8(lambdaMethod.getDescriptorIndex()).startsWith(enclosingParameter)) {
            lambdaMethod.setEnclosingInstanceParameterIndex(0);
        }
    }

    private static List<Instruction> extractParametersFromStack(Deque<Instruction> stack, BaseType parameterTypes) {
        if (parameterTypes == null) {
            return null;
        }

        switch (parameterTypes.size()) {
            case 0:
                return null;
            case 1:
                Instruction parameter = stack.pop();
//                if (parameter.isNewArray()) {
//                    parameter = NewArrayMaker.make(statements, parameter);
//                }
                return Collections.singletonList(parameter);
            default:
                List<Instruction> parameters = new ArrayList<>();
                int count = parameterTypes.size() - 1;

                for (int i=count; i>=0; --i) {
                    if (!stack.isEmpty()) {
                        parameter = stack.pop();
//                        if (parameter.isNewArray()) {
//                            parameter = NewArrayMaker.make(statements, parameter);
//                        }
                        parameters.add(parameter);
                    }
                }

                Collections.reverse(parameters);
                return parameters;
        }
    }

    private static List<String> prepareLambdaParameterNames(List<String> formalParameters, int parameterCount) {
        if (formalParameters == null || parameterCount == 0) {
            return Collections.emptyList();
        }
        if (formalParameters.size() == parameterCount) {
            return formalParameters;
        }
        return formalParameters.subList(formalParameters.size() - parameterCount, formalParameters.size());
    }

    /** Gives the constants passed to the call site the type it expects, to write booleans and characters as such. */
    private static void setConstantTypes(String indyDescriptor, List<Instruction> indyParameters) {
        if (indyParameters == null) {
            return;
        }
        Type[] types = Type.getArgumentTypes(indyDescriptor);
        for (int i = 0; i < indyParameters.size(); i++) {
            if (indyParameters.get(i) instanceof IConst iConst) {
                iConst.setSignature(types[i].getSignature());
            } else if (indyParameters.get(i) instanceof ILoad iload) {
                iload.setParameterSignature(types[i].getSignature());
            }
        }
    }
}
