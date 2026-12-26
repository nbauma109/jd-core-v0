/**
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
 */
package jd.core.process.analyzer.classfile.reconstructor;

import org.apache.bcel.Const;
import org.apache.bcel.classfile.ConstantCP;
import org.apache.bcel.classfile.ConstantFieldref;
import org.apache.bcel.classfile.ConstantNameAndType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import jd.core.model.instruction.bytecode.instruction.LoadInstruction;
import jd.core.model.instruction.bytecode.instruction.GetField;
import jd.core.model.classfile.ClassFile;
import jd.core.model.classfile.ConstantPool;
import jd.core.model.classfile.Field;
import jd.core.model.classfile.LocalVariable;
import jd.core.model.classfile.LocalVariables;
import jd.core.model.classfile.Method;
import jd.core.model.instruction.bytecode.ByteCodeConstants;
import jd.core.model.instruction.bytecode.instruction.CheckCast;
import jd.core.model.instruction.bytecode.instruction.IndexInstruction;
import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.bytecode.instruction.InvokeNew;
import jd.core.model.instruction.bytecode.instruction.Invokespecial;
import jd.core.process.analyzer.instruction.fast.visitor.CheckLocalVariableUsedVisitor;
import jd.core.util.SignatureUtil;
import jd.core.util.UtilConstants;

public class NewInstructionReconstructorBase
{
    protected NewInstructionReconstructorBase() {
    }

    /**
     * Methode permettant l'affichage des variables locales d'une méthode d'une
     * outer class dans une inner class.
     */
    public static void initAnonymousClassConstructorParameterName(
        ClassFile classFile, Method method, InvokeNew invokeNew)
    {
        ConstantPool constants = classFile.getConstantPool();
        ConstantCP cmr = constants.getConstantMethodref(invokeNew.getIndex());
        String internalClassName = constants.getConstantClassName(
            cmr.getClassIndex());
        ClassFile innerClassFile =
            classFile.getInnerClassFile(internalClassName);

        if (innerClassFile != null)
        {
            // Initialize inner and anonymous class field names
            ConstantPool innerConstants = innerClassFile.getConstantPool();
            LocalVariables localVariables = method.getLocalVariables();

            int index;
            for (Field innerField : innerClassFile.getFields())
            {
                index = innerField.getAnonymousClassConstructorParameterIndex();

                if (index != UtilConstants.INVALID_INDEX)
                {
                    innerField.setAnonymousClassConstructorParameterIndex(UtilConstants.INVALID_INDEX);
                    Instruction arg = searchInstructionInArgs(constants, invokeNew, index);
                    if (arg != null)
                    {
                        if (arg.getOpcode() == Const.CHECKCAST) {
                            arg = ((CheckCast)arg).getObjectref();
                        }

                        int argOpCode = arg.getOpcode();
                        if (argOpCode == ByteCodeConstants.LOAD
                         || argOpCode == Const.ALOAD
                         || argOpCode == Const.ILOAD) {
                            LocalVariable lv =
                                localVariables
                                    .getLocalVariableWithIndexAndOffset(
                                        ((IndexInstruction)arg).getIndex(),
                                        arg.getOffset());

                            if (lv != null)
                            {
                                // Ajout du nom du parametre au ConstantPool
                                // de la classe anonyme
                                String name =
                                    constants.getConstantUtf8(lv.getNameIndex());
                                innerField.setOuterMethodLocalVariableNameIndex(innerConstants.addConstantUtf8(name));
                                innerField.setOuterMethodLocalVariable(lv, constants);
                                innerField.setConstantPool(innerConstants);
                                // Ajout du flag 'final' sur la variable
                                // locale de la méthode contenant
                                // l'instruction "new"
                                lv.setFinalFlag(true);
                            }
                        }
                    }
                }
            }

            initCapturedParameterNames(classFile, method, invokeNew, innerClassFile);
        }
    }

    /**
     * ECJ's instance initializers read the captured variables from the parameters of the constructor, not from
     * fields: these parameters take the names of the variables passed by the "new" instruction.
     */
    private static void initCapturedParameterNames(
            ClassFile classFile, Method method, InvokeNew invokeNew, ClassFile innerClassFile)
    {
        if (innerClassFile.getInternalAnonymousClassName() == null) {
            return;
        }

        ConstantPool constants = classFile.getConstantPool();
        ConstantPool innerConstants = innerClassFile.getConstantPool();
        ConstantCP cmr = constants.getConstantMethodref(invokeNew.getIndex());
        ConstantNameAndType nameAndType = constants.getConstantNameAndType(cmr.getNameAndTypeIndex());
        Method constructor = innerClassFile.getMethod(
                constants.getConstantUtf8(nameAndType.getNameIndex()),
                constants.getConstantUtf8(nameAndType.getSignatureIndex()));

        if (constructor == null || constructor.getFastNodes() == null) {
            return;
        }

        for (LoadInstruction load : findLoads(innerConstants, constructor.getFastNodes())) {
            LocalVariable parameter = load.getIndex() == 0 ? null : constructor.getLocalVariables()
                    .getLocalVariableWithIndexAndOffset(load.getIndex(), load.getOffset());
            // A parameter lives from the start: a local variable reusing its slot is not a captured variable
            if (parameter == null || parameter.getStartPc() != 0) {
                continue;
            }
            Instruction arg = searchInstructionInArgs(constants, invokeNew, load.getIndex() - 1);
            Supplier<String> name = arg == null ? null : capturedVariableName(classFile, method, arg);
            if (name != null) {
                parameter.followName(name, innerConstants);
                constructor.addCapturedParameterSlot(load.getIndex());
            }
        }
    }

    private static boolean isConstructorCall(ConstantPool constants, Instruction instruction) {
        return instruction.getOpcode() == Const.INVOKESPECIAL && constants.getConstantNameAndType(constants
                .getConstantMethodref(((Invokespecial) instruction).getIndex()).getNameAndTypeIndex())
                .getNameIndex() == constants.getInstanceConstructorIndex();
    }

    private static List<LoadInstruction> findLoads(ConstantPool constants, List<Instruction> instructions) {
        List<LoadInstruction> loads = new ArrayList<>();
        for (Instruction instruction : instructions) {
            // The arguments of the super constructor call are not captured variables
            if (!isConstructorCall(constants, instruction)) {
                // The visitor which the layouter checks the parameters with: it sees every operand
                CheckLocalVariableUsedVisitor.visit(used -> {
                    if (used instanceof LoadInstruction load) {
                        loads.add(load);
                    }
                    return false;
                }, instruction);
            }
        }
        return loads;
    }

    /** The name of the variable passed to the constructor, to be read once the enclosing method is analyzed. */
    private static Supplier<String> capturedVariableName(ClassFile classFile, Method method, Instruction arg)
    {
        ConstantPool constants = classFile.getConstantPool();

        if (arg instanceof LoadInstruction load) {
            LocalVariable lv = method.getLocalVariables()
                    .getLocalVariableWithIndexAndOffset(load.getIndex(), load.getOffset());
            if (lv == null) {
                return null;
            }
            lv.setFinalFlag(true);
            return () -> lv.getName(constants);
        }
        // Variable already captured by the class creating the instance, or by one enclosing it
        if (arg instanceof GetField getField) {
            ConstantFieldref fieldref = constants.getConstantFieldref(getField.getIndex());
            ConstantNameAndType nameAndType = constants.getConstantNameAndType(fieldref.getNameAndTypeIndex());
            String fieldName = constants.getConstantUtf8(nameAndType.getNameIndex());
            Field field = findField(classFile, constants.getConstantClassName(fieldref.getClassIndex()),
                    fieldName, constants.getConstantUtf8(nameAndType.getSignatureIndex()));
            String declaredName = fieldName.replaceFirst("^val\\$", "");
            // The field is bound to the variable it captures when the method declaring that one is analyzed
            return () -> field == null || field.getOuterMethodLocalVariableNameIndex() == UtilConstants.INVALID_INDEX
                    ? declaredName
                    : field.getOuterMethodLocalVariableName();
        }
        return null;
    }

    private static Field findField(ClassFile classFile, String className, String fieldName, String signature) {
        for (ClassFile owner = classFile; owner != null; owner = owner.getOuterClass()) {
            if (owner.getThisClassName().equals(className)) {
                return owner.getField(fieldName, signature);
            }
        }
        return null;
    }

    private static Instruction searchInstructionInArgs(
            ConstantPool constants, InvokeNew invokeNew, int localSlotIndex) {
        ConstantCP methodRef = constants.getConstantMethodref(invokeNew.getIndex());
        ConstantNameAndType nameAndType =
                constants.getConstantNameAndType(methodRef.getNameAndTypeIndex());
        String descriptor = constants.getConstantUtf8(nameAndType.getSignatureIndex());
        List<String> parameterSignatures = SignatureUtil.getParameterSignatures(descriptor);

        int slot = 0;
        int parameterIndex = 0;
        while (parameterIndex < parameterSignatures.size() && slot < localSlotIndex) {
            String signature = parameterSignatures.get(parameterIndex++);
            slot += "J".equals(signature) || "D".equals(signature) ? 2 : 1;
        }
        if (slot != localSlotIndex) {
            return null;
        }

        List<Instruction> args = invokeNew.getArgs();
        int removedParameterCount = parameterSignatures.size() - args.size();
        int trailingParameterCount = removedParameterCount > 0
                && descriptor.endsWith("$1;)V") ? 1 : 0;
        parameterIndex -= removedParameterCount - trailingParameterCount;
        return parameterIndex >= 0 && parameterIndex < args.size()
                ? args.get(parameterIndex)
                : null;
    }
}
