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
package jd.core.model.classfile;


import java.util.BitSet;
import org.apache.bcel.Const;
import org.apache.bcel.classfile.AnnotationDefault;
import org.apache.bcel.classfile.Attribute;
import org.apache.bcel.classfile.Code;
import org.apache.bcel.classfile.CodeException;
import org.apache.bcel.classfile.ElementValue;
import org.apache.bcel.classfile.ExceptionTable;
import org.apache.bcel.classfile.FieldOrMethod;
import org.apache.bcel.classfile.LineNumber;
import org.apache.bcel.classfile.LineNumberTable;
import org.apache.bcel.classfile.LocalVariable;
import org.apache.bcel.classfile.LocalVariableTable;
import org.apache.bcel.classfile.LocalVariableTypeTable;
import org.apache.bcel.classfile.ParameterAnnotationEntry;
import org.apache.bcel.classfile.RuntimeInvisibleParameterAnnotations;
import org.apache.bcel.classfile.RuntimeVisibleParameterAnnotations;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker.MethodTypes;

import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.bytecode.instruction.LambdaInstruction;
import jd.core.util.ReleaseApi;

public class Method extends Base implements SignatureInfo
{
    private final FieldOrMethod fieldOrMethod;
    private final BitSet capturedParameterSlots = new BitSet();
    private boolean containsError;
    private boolean canonicalRecordConstructor;
    private boolean compactRecordConstructor;
    private int enclosingInstanceParameterIndex = -1;
    private int[] exceptionIndexes; // NO_UCD (use final)
    private byte[] code; // NO_UCD (use final)
    private LineNumber[] lineNumbers; // NO_UCD (use final)
    private CodeException[] codeExceptions;
    private CodeException[] codeExceptionsBeforeNormalization;
    private CodeException[] exceptionTable;
    private final List<int[]> tryResources = new ArrayList<>();
    private final List<LambdaInstruction> lambdas = new ArrayList<>();
    private final java.util.Set<Integer> recordAccessOffsets = new java.util.HashSet<>();
    private final java.util.Set<jd.core.model.classfile.LocalVariable> recordTemporaries = new java.util.HashSet<>();
    private ParameterAnnotationEntry[] visibleParameterAnnotations; // NO_UCD (use final)
    private ParameterAnnotationEntry[] invisibleParameterAnnotations; // NO_UCD (use final)
    private ElementValue defaultAnnotationValue; // NO_UCD (use final)
    private List<Instruction> instructions;
    private List<Instruction> fastNodes;
    private LocalVariables localVariables;

    /**
     * Champs permettant l'affichage des parametres des instanciations des
     * classes anonymes.
     */
    private int superConstructorParameterCount;

    /** Whether the parameters of this constructor are the components of its record. */
    public boolean isCanonicalRecordConstructor() {
        return canonicalRecordConstructor;
    }

    public void setCanonicalRecordConstructor(boolean canonicalRecordConstructor) {
        this.canonicalRecordConstructor = canonicalRecordConstructor;
    }

    /** Whether this canonical constructor is written without a parameter list and field assignments. */
    public boolean isCompactRecordConstructor() {
        return compactRecordConstructor;
    }

    public void setCompactRecordConstructor(boolean compactRecordConstructor) {
        this.compactRecordConstructor = compactRecordConstructor;
    }

    public int getEnclosingInstanceParameterIndex() {
        return enclosingInstanceParameterIndex;
    }

    public void setEnclosingInstanceParameterIndex(int index) {
        enclosingInstanceParameterIndex = index;
    }

    public Method(FieldOrMethod fieldOrMethod)
    {
        super(fieldOrMethod.getAccessFlags(), fieldOrMethod.getAttributes());
        this.fieldOrMethod = fieldOrMethod;
        this.containsError = false;
        this.exceptionIndexes = null;
        this.code = null;
        this.localVariables = null;
        this.lineNumbers = null;
        this.codeExceptions = null;
        this.visibleParameterAnnotations = null;
        this.invisibleParameterAnnotations = null;
        this.defaultAnnotationValue = null;
        this.superConstructorParameterCount = 0;

        Code ac = null;

        for (Attribute attribute : fieldOrMethod.getAttributes())
        {
            switch (attribute.getTag())
            {
            case Const.ATTR_EXCEPTIONS:
                this.exceptionIndexes =
                    ((ExceptionTable)attribute).getExceptionIndexTable();
                break;
            case Const.ATTR_CODE:
                ac = (Code)attribute;
                break;
            case Const.ATTR_RUNTIME_VISIBLE_PARAMETER_ANNOTATIONS:
                this.visibleParameterAnnotations =
                    ((RuntimeVisibleParameterAnnotations)attribute).getParameterAnnotationEntries();
                break;
            case Const.ATTR_RUNTIME_INVISIBLE_PARAMETER_ANNOTATIONS:
                this.invisibleParameterAnnotations =
                    ((RuntimeInvisibleParameterAnnotations)attribute).getParameterAnnotationEntries();
                break;
            case Const.ATTR_ANNOTATION_DEFAULT:
                this.defaultAnnotationValue =
                    ((AnnotationDefault)attribute).getDefaultValue();
                break;
            }
        }

        if (ac != null)
        {
            this.code = ac.getCode();

            // localVariables
            LocalVariableTable alvt = ac.getLocalVariableTable();
            if (alvt != null && alvt.getLocalVariableTable().length > 0)
            {
                LocalVariableTypeTable alvtt = (LocalVariableTypeTable) Stream.of(ac.getAttributes())
                        .filter(LocalVariableTypeTable.class::isInstance).findAny().orElse(null);
                LocalVariable[] localVariableTypeTable = Optional.ofNullable(alvtt)
                        .map(LocalVariableTypeTable::getLocalVariableTypeTable).orElse(null);
                this.localVariables = new LocalVariables(
                    Stream.of(alvt.getLocalVariableTable())
                        .map(jd.core.model.classfile.LocalVariable::new)
                        .toArray(jd.core.model.classfile.LocalVariable[]::new),
                    Optional.ofNullable(localVariableTypeTable).map(Stream::of).orElseGet(Stream::empty)
                        .map(jd.core.model.classfile.LocalVariable::new)
                        .toArray(jd.core.model.classfile.LocalVariable[]::new));
            }

            // lineNumbers
            LineNumberTable ant = ac.getLineNumberTable();
            this.lineNumbers = Optional.ofNullable(ant).map(LineNumberTable::getLineNumberTable).orElse(null);

            // codeExceptions
            this.exceptionTable = ac.getExceptionTable();
            this.codeExceptions = this.exceptionTable;
        }
    }

    public boolean containsError()
    {
        return containsError;
    }

    public void setContainsError(boolean containsError)
    {
        this.containsError = containsError;
    }

    public int[] getExceptionIndexes()
    {
        return this.exceptionIndexes;
    }

    public LocalVariables getLocalVariables()
    {
        return this.localVariables;
    }

    public void setLocalVariables(LocalVariables llv)
    {
        this.localVariables = llv;
    }

    public List<Instruction> getInstructions()
    {
        return instructions;
    }
    public void setInstructions(List<Instruction> instructions)
    {
        this.instructions = instructions;
    }

    public List<Instruction> getFastNodes()
    {
        return fastNodes;
    }

    public void setFastNodes(List<Instruction> fastNodes)
    {
        this.fastNodes = fastNodes;
    }

    public byte[] getCode()
    {
        return this.code;
    }

    public LineNumber[] getLineNumbers()
    {
        return lineNumbers;
    }

    /**
     * Resources of try-with-resources statements whose cleanup plumbing was removed
     * before the structure of the method was rebuilt: {variable index, offset of
     * the declaration, offset where the body of the statement ends}.
     */
    public List<int[]> getTryResources()
    {
        return this.tryResources;
    }

    /** Variables holding the components read by the record pattern being reconstructed. */
    public java.util.Set<jd.core.model.classfile.LocalVariable> getRecordTemporaries()
    {
        return this.recordTemporaries;
    }

    /** Offsets of the accessor calls of record patterns, whose protected ranges throw a MatchException. */
    public java.util.Set<Integer> getRecordAccessOffsets()
    {
        return this.recordAccessOffsets;
    }

    public CodeException[] getCodeExceptions()
    {
        return this.codeExceptions;
    }

    /**
     * The exception table as it was before the try-with-resources were normalized: the entries which the normalization
     * removed are needed again when the method is analyzed again from its bytecode.
     */
    public void rememberCodeExceptionsBeforeNormalization(CodeException[] codeExceptions)
    {
        if (this.codeExceptionsBeforeNormalization == null) {
            this.codeExceptionsBeforeNormalization = codeExceptions;
        }
    }

    /** Gives back the entries which the normalization removed, if it ran: the rest of the table is as it was */
    public void restoreCodeExceptionsBeforeNormalization()
    {
        if (this.codeExceptionsBeforeNormalization != null) {
            this.codeExceptions = this.codeExceptionsBeforeNormalization;
        }
    }

    public void resetCodeExceptions()
    {
        this.codeExceptions = this.exceptionTable == null ? null : this.exceptionTable.clone();
        this.tryResources.clear();
    }

    public void setCodeExceptions(CodeException[] codeExceptions)
    {
        this.codeExceptions = codeExceptions;
    }

    public ParameterAnnotationEntry[] getVisibleParameterAnnotations()
    {
        return this.visibleParameterAnnotations;
    }

    public ParameterAnnotationEntry[] getInvisibleParameterAnnotations()
    {
        return this.invisibleParameterAnnotations;
    }

    public ElementValue getDefaultAnnotationValue()
    {
        return this.defaultAnnotationValue;
    }

    public int getSuperConstructorParameterCount()
    {
        return superConstructorParameterCount;
    }

    public void setSuperConstructorParameterCount(int count)
    {
        this.superConstructorParameterCount = count;
    }

    /** The lambdas written in the method. */
    public List<LambdaInstruction> getLambdas() {
        return lambdas;
    }

    public int getNameIndex() {
        return fieldOrMethod.getNameIndex();
    }

    public String getName(ConstantPool constants) {
        return constants.getConstantUtf8(fieldOrMethod.getNameIndex());
    }

    public String getDescriptor(ConstantPool constants) {
        return constants.getConstantUtf8(fieldOrMethod.getSignatureIndex());
    }

    @Override
    public int getDescriptorIndex() {
        return fieldOrMethod.getSignatureIndex();
    }

    /**
     * A method is found in a super type through its generic signature, whatever its reference parameters are:
     * {@code test(String)} does not override {@code Predicate<ObjectStreamClass>.test(T)}, as the type argument
     * which the class gives to {@code T} is not {@code String}.
     */
    private static boolean hasTheParametersOfTheOverridden(ClassFile classFile, String name, String descriptor, String overriddenDescriptor)
    {
        if (descriptor.equals(overriddenDescriptor)) {
            return true;
        }
        TypeMaker typeMaker = new TypeMaker(classFile.getLoader());
        MethodTypes inherited = typeMaker.makeMethodTypes(classFile.getThisClassName(), name, overriddenDescriptor);
        MethodTypes own = typeMaker.makeMethodTypes(classFile.getThisClassName(), name, descriptor);
        return inherited == null || own == null || inherited.getParameterTypes() == null || own.getParameterTypes() == null
                || inherited.getParameterTypes().equals(own.getParameterTypes());
    }

    public boolean isOverride(ClassFile classFile) {
        ConstantPool cp = classFile.getConstantPool();
        if (getNameIndex() != cp.getInstanceConstructorIndex()
         && getNameIndex() != cp.getClassConstructorIndex()
         && (getAccessFlags() & (Const.ACC_PRIVATE|Const.ACC_ABSTRACT|Const.ACC_STATIC)) == 0) {
            String name = getName(cp);
            String descriptor = getDescriptor(cp);
            ClassFile declaring = classFile.findSuperClassOrInterfaceDeclaring(name, descriptor);
            Method overridden = declaring == null ? null : declaring.getMethod(name, descriptor);
            // (the method is declared by the class or by one of its super types: its descriptor is in the pool of its owner)
            ClassFile owner = overridden == null ? null : declaring.findOwnerOf(overridden);
            if (overridden != null && canOverride(overridden)
                    && existsInTheReleaseOf(classFile, owner, overridden)
                    && (owner == null || hasTheParametersOfTheOverridden(classFile, name, descriptor,
                            overridden.getDescriptor(owner.getConstantPool())))) {
                return true;
            }
        }
        return false;
    }

    /**
     * The decompiler loads the classes of the running JDK: a method of the JDK which is newer than the class does not
     * exist for its compiler, which then rejects the '@Override' ('javac --release').
     */
    private static boolean existsInTheReleaseOf(ClassFile classFile, ClassFile declaring, Method overridden) {
        if (declaring == null) {
            return true;
        }
        // (the major version 52 is the release 8)
        int release = classFile.getMajorVersion() - 44;
        return declaring.getMajorVersion() <= classFile.getMajorVersion()
                || ReleaseApi.hasMethod(internalNameOf(declaring), overridden.getName(declaring.getConstantPool()),
                        overridden.getDescriptor(declaring.getConstantPool()), release);
    }

    /** The internal class name of a class file is a signature: 'Ljava/io/ByteArrayOutputStream;' */
    private static String internalNameOf(ClassFile classFile) {
        String signature = classFile.getInternalClassName();
        return signature.substring(1, signature.length() - 1);
    }

    private boolean canOverride(Method inherited) {
        int inheritedFlags = inherited.getAccessFlags();
        if ((inheritedFlags & (Const.ACC_PRIVATE | Const.ACC_STATIC | Const.ACC_FINAL)) != 0) {
            return false;
        }
        if ((inheritedFlags & Const.ACC_PUBLIC) != 0) {
            return (getAccessFlags() & Const.ACC_PUBLIC) != 0;
        }
        return (inheritedFlags & Const.ACC_PROTECTED) == 0
                || (getAccessFlags() & (Const.ACC_PUBLIC | Const.ACC_PROTECTED)) != 0;
    }

    public boolean isLambda(ConstantPool constants) {
        return getName(constants).startsWith("lambda$");
    }

    public org.apache.bcel.classfile.Method getMethod() {
        return (org.apache.bcel.classfile.Method) fieldOrMethod;
    }

    /** A constructor parameter holding a captured variable is written under the name of that variable. */
    public void addCapturedParameterSlot(int slot)
    {
        capturedParameterSlots.set(slot);
    }

    public boolean isCapturedParameterSlot(int slot)
    {
        return capturedParameterSlots.get(slot);
    }

}
