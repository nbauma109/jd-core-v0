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
package jd.core.process.analyzer.classfile;

import org.apache.bcel.Const;
import org.apache.bcel.classfile.AnnotationEntry;
import org.apache.bcel.classfile.Annotations;
import org.apache.bcel.classfile.Attribute;
import org.apache.bcel.classfile.Constant;
import org.apache.bcel.classfile.ConstantCP;
import org.apache.bcel.classfile.ConstantFieldref;
import org.apache.bcel.classfile.ConstantNameAndType;
import org.apache.bcel.classfile.Record;
import org.apache.bcel.classfile.Signature;
import org.apache.bcel.classfile.RecordComponentInfo;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.ExceptionUtil;
import org.jd.core.v1.util.StringConstants;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import jd.core.model.classfile.ClassFile;
import jd.core.model.classfile.ConstantPool;
import jd.core.model.classfile.Field;
import jd.core.model.classfile.LocalVariables;
import jd.core.model.classfile.Method;
import jd.core.model.classfile.RecordComponent;
import jd.core.model.instruction.bytecode.ByteCodeConstants;
import jd.core.model.instruction.bytecode.instruction.ALoad;
import jd.core.model.instruction.bytecode.instruction.ArrayStoreInstruction;
import jd.core.model.instruction.bytecode.instruction.BinaryOperatorInstruction;
import jd.core.model.instruction.bytecode.instruction.GetStatic;
import jd.core.model.instruction.bytecode.instruction.IConst;
import jd.core.model.instruction.bytecode.instruction.IfCmp;
import jd.core.model.instruction.bytecode.instruction.IfInstruction;
import jd.core.model.instruction.bytecode.instruction.IndexInstruction;
import jd.core.model.instruction.bytecode.instruction.InitArrayInstruction;
import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.bytecode.instruction.Invokespecial;
import jd.core.model.instruction.bytecode.instruction.Invokestatic;
import jd.core.model.instruction.bytecode.instruction.Invokevirtual;
import jd.core.model.instruction.bytecode.instruction.Pop;
import jd.core.model.instruction.bytecode.instruction.PutField;
import jd.core.model.instruction.bytecode.instruction.PutStatic;
import jd.core.model.instruction.bytecode.instruction.ReturnInstruction;
import jd.core.model.instruction.fast.FastConstants;
import jd.core.model.instruction.fast.instruction.FastLabel;
import jd.core.model.reference.ReferenceMap;
import jd.core.process.analyzer.classfile.reconstructor.AssignmentInstructionReconstructor;
import jd.core.process.analyzer.classfile.reconstructor.DotClass118AReconstructor;
import jd.core.process.analyzer.classfile.reconstructor.DotClass14Reconstructor;
import jd.core.process.analyzer.classfile.reconstructor.DotNewReconstructor;
import jd.core.process.analyzer.classfile.reconstructor.DotSuperReconstructor;
import jd.core.process.analyzer.classfile.reconstructor.EcjTryWithResourcesReconstructor;
import jd.core.process.analyzer.classfile.reconstructor.DupStoreThisReconstructor;
import jd.core.process.analyzer.classfile.reconstructor.EcjStringSwitchReconstructor;
import jd.core.process.analyzer.classfile.reconstructor.InitDexEnumFieldsReconstructor;
import jd.core.process.analyzer.classfile.reconstructor.InitInstanceFieldsReconstructor;
import jd.core.process.analyzer.classfile.reconstructor.LambdaCaptureNameReconstructor;
import jd.core.process.analyzer.classfile.reconstructor.InitStaticFieldsReconstructor;
import jd.core.process.analyzer.classfile.reconstructor.NewInstructionReconstructor;
import jd.core.process.analyzer.classfile.reconstructor.OuterReferenceReconstructor;
import jd.core.process.analyzer.classfile.reconstructor.PostIncReconstructor;
import jd.core.process.analyzer.classfile.reconstructor.PreIncReconstructor;
import jd.core.process.analyzer.classfile.reconstructor.PatternMatchingReconstructor;
import jd.core.process.analyzer.classfile.reconstructor.PatternSwitchReconstructor;
import jd.core.process.analyzer.classfile.reconstructor.SimpleNewInstructionReconstructor;
import jd.core.process.analyzer.classfile.reconstructor.TryWithResourcesReconstructor;
import jd.core.process.analyzer.classfile.visitor.CheckCastAndConvertInstructionVisitor;
import jd.core.process.analyzer.classfile.visitor.ReplaceOuterReferenceVisitor;
import jd.core.process.analyzer.classfile.visitor.AddWildcardCastVisitor;
import jd.core.process.analyzer.classfile.visitor.ReplaceBooleanTernaryVisitor;
import jd.core.process.analyzer.classfile.visitor.ReplaceBoxingVisitor;
import jd.core.process.analyzer.classfile.visitor.ReplaceRedundantCastVisitor;
import jd.core.process.analyzer.classfile.visitor.ReplaceStringBuxxxerVisitor;
import jd.core.process.analyzer.classfile.visitor.SetConstantTypeInStringIndexOfMethodsVisitor;
import jd.core.process.analyzer.instruction.bytecode.InstructionListBuilder;
import jd.core.process.analyzer.instruction.fast.DupLocalVariableAnalyzer;
import jd.core.process.analyzer.instruction.fast.FastInstructionListBuilder;
import jd.core.process.analyzer.instruction.fast.ReturnLineNumberAnalyzer;
import jd.core.process.analyzer.instruction.fast.reconstructor.InitArrayInstructionReconstructor;
import jd.core.process.analyzer.util.RecordHelper;
import jd.core.process.analyzer.variable.VariableNameGenerator;
import jd.core.process.deserializer.ClassFileDeserializer;

public final class ClassFileAnalyzer
{
    private static final String SYNTHETIC_ACCESS_CONSTRUCTOR_SUFFIX = "$1;)V";

    private ClassFileAnalyzer() {
    }

    public static void analyze(ReferenceMap referenceMap, ClassFile classFile)
    {
        // Creation du tableau associatif [nom de classe interne, objet class].
        // Ce tableau est utilisé pour la suppression des accesseurs des
        // classes internes.
        Map<String, ClassFile> innerClassesMap;
        if (classFile.getInnerClassFiles() != null)
        {
            innerClassesMap = new HashMap<>(10);
            innerClassesMap.put(classFile.getThisClassName(), classFile);
            populateInnerClassMap(innerClassesMap, classFile);
        }
        else
        {
            innerClassesMap = null;
        }

        preAnalyzeClass(referenceMap, innerClassesMap, classFile);

        // Generation des listes d'instructions
        // Creation du tableau des variables locales si necessaire
        analyzeClass(referenceMap, innerClassesMap, classFile);
    }

    private static void populateInnerClassMap(
            Map<String, ClassFile> innerClassesMap, ClassFile classFile)
    {
        List<ClassFile> innerClassFiles = classFile.getInnerClassFiles();

        if (innerClassFiles != null)
        {
            for (ClassFile innerClassFile : innerClassFiles) {
                innerClassesMap.put(
                        innerClassFile.getThisClassName(), innerClassFile);
                populateInnerClassMap(innerClassesMap, innerClassFile);
            }
        }
    }

    private static void preAnalyzeClass(
            ReferenceMap referenceMap,
            Map<String, ClassFile> innerClassesMap,
            ClassFile classFile)
    {
        if (isCompilerGenerated(classFile)) {
            // All switch maps must be available before analyzing nested consumers.
            analyzeSyntheticClass(classFile);
        }
        else
        {
            // L'analyse preliminaire permet d'identifier l'attribut de chaque
            // classe interne non statique portant la reference vers la classe
            // externe. 'PreAnalyzeMethods' doit être execute avant l'analyse
            // des classes internes. Elle permet egalement de construire la liste
            // des accesseurs et de parser les tableaux "SwitchMap" produit par le
            // compilateur d'Eclipse et utilisé pour le Switch+Enum.
            preAnalyzeMethods(classFile);

            List<ClassFile> innerClassFiles = classFile.getInnerClassFiles();
            if (innerClassFiles != null)
            {
                for (ClassFile innerClassFile : innerClassFiles) {
                    preAnalyzeClass(referenceMap, innerClassesMap, innerClassFile);
                }
            }
        }
    }

    /**
     * Compilers declare synthetic the classes holding their switch maps. Kotlin also declares synthetic classes whose
     * methods are written in the source, and which are analyzed like any other class.
     */
    private static boolean isCompilerGenerated(ClassFile classFile)
    {
        ConstantPool constants = classFile.getConstantPool();
        return (classFile.getAccessFlags() & Const.ACC_SYNTHETIC) != 0
                && Arrays.stream(classFile.getMethods()).allMatch(method ->
                        method.getNameIndex() == constants.getClassConstructorIndex()
                        || (method.getAccessFlags() & (Const.ACC_SYNTHETIC|Const.ACC_BRIDGE)) != 0);
    }

    private static void analyzeClass(
            ReferenceMap referenceMap,
            Map<String, ClassFile> innerClassesMap,
            ClassFile classFile)
    {
        if (!isCompilerGenerated(classFile))
        {
            // Analyse des classes internes avant l'analyse de la classe pour
            // afficher correctement des classes anonymes.
            List<ClassFile> innerClassFiles = classFile.getInnerClassFiles();
            if (innerClassFiles != null)
            {
                for (ClassFile innerClassFile : innerClassFiles) {
                    analyzeClass(referenceMap, innerClassesMap, innerClassFile);
                }
            }

            // Analyse de la classe
            checkUnicityOfFieldNames(classFile);
            checkUnicityOfFieldrefNames(classFile);
            analyzeMethods(referenceMap, innerClassesMap, classFile);
            checkAssertionsDisabledField(classFile);

            if ((classFile.getAccessFlags() & Const.ACC_ENUM) != 0) {
                analyzeEnum(classFile);
            }
        }
    }

    private static void analyzeSyntheticClass(ClassFile classFile)
    {
        // Recherche des classes internes utilisees par les instructions
        // Switch+Enum generees par les compilateurs autre qu'Eclipse.

        if (classFile.isStatic() &&
                classFile.getOuterClass() != null &&
                classFile.getInternalAnonymousClassName() != null &&
                classFile.getFields().length > 0 &&
                classFile.getMethods().length == 1 &&
                (classFile.getMethod(0).getAccessFlags() &
                        (Const.ACC_PUBLIC|Const.ACC_PROTECTED|Const.ACC_PRIVATE|Const.ACC_STATIC|Const.ACC_FINAL|Const.ACC_SYNTHETIC)) ==
                        Const.ACC_STATIC)
        {
            ClassFile outerClassFile = classFile.getOuterClass();
            ConstantPool outerConstants = outerClassFile.getConstantPool();
            ConstantPool constants = classFile.getConstantPool();
            Method method = classFile.getMethod(0);

            try
            {
                // Build instructions
                List<Instruction> list = new ArrayList<>();
                List<Instruction> listForAnalyze = new ArrayList<>();

                InstructionListBuilder.build(
                        classFile, method, list, listForAnalyze);

                /* Parse static method
                 * static {
                 *  $SwitchMap$basic$data$TestEnum$enum2 = new int[enum2.values().length];
                 *  try { $SwitchMap$basic$data$TestEnum$enum2[enum2.E.ordinal()] = 1; } catch(NoSuchFieldError ex) { }
                 *  try { $SwitchMap$basic$data$TestEnum$enum2[enum2.F.ordinal()] = 2; } catch(NoSuchFieldError ex) { }
                 *  $SwitchMap$basic$data$TestEnum$enum1 = new int[enum1.values().length];
                 *  try { $SwitchMap$basic$data$TestEnum$enum1[enum1.A.ordinal()] = 1; } catch(NoSuchFieldError ex) { }
                 *  try { $SwitchMap$basic$data$TestEnum$enum1[enum1.B.ordinal()] = 2; } catch(NoSuchFieldError ex) { }
                 * }
                 */
                int length = list.size();

                PutStatic ps;
                ConstantFieldref cfr;
                ConstantNameAndType cnat;
                Field field;
                String fieldName;
                List<Integer> enumNameIndexes;
                Instruction instruction;
                String enumName;
                int outerEnumNameIndex;
                for (int index=0; index<length; index++)
                {
                    if (list.get(index).getOpcode() != Const.PUTSTATIC) {
                        break;
                    }

                    ps = (PutStatic)list.get(index);
                    cfr = constants.getConstantFieldref(ps.getIndex());
                    if (cfr.getClassIndex() != classFile.getThisClassIndex()) {
                        break;
                    }

                    cnat = constants.getConstantNameAndType(cfr.getNameAndTypeIndex());

                    // Search field
                    field = searchField(classFile, cnat);
                    if (field == null || (field.getAccessFlags() &
                            (Const.ACC_PUBLIC|Const.ACC_PROTECTED|Const.ACC_PRIVATE|Const.ACC_STATIC|Const.ACC_FINAL|Const.ACC_SYNTHETIC)) !=
                            (Const.ACC_STATIC|Const.ACC_SYNTHETIC|Const.ACC_FINAL)) {
                        break;
                    }

                    fieldName = constants.getConstantUtf8(cnat.getNameIndex());
                    if (! fieldName.startsWith("$SwitchMap$")) {
                        break;
                    }

                    enumNameIndexes = new ArrayList<>();

                    for (index+=3; index<length; index+=3)
                    {
                        instruction = list.get(index-2);

                        if (instruction.getOpcode() != ByteCodeConstants.ARRAYSTORE ||
                                list.get(index-1).getOpcode() != Const.GOTO ||
                                list.get(index).getOpcode() != Const.ASTORE) {
                            break;
                        }

                        instruction = ((ArrayStoreInstruction)instruction).getIndexref();

                        if (instruction.getOpcode() != Const.INVOKEVIRTUAL) {
                            break;
                        }

                        instruction = ((Invokevirtual)instruction).getObjectref();

                        if (instruction.getOpcode() != Const.GETSTATIC) {
                            break;
                        }

                        cfr = constants.getConstantFieldref(
                                ((GetStatic)instruction).getIndex());
                        cnat = constants.getConstantNameAndType(
                                cfr.getNameAndTypeIndex());
                        enumName = constants.getConstantUtf8(cnat.getNameIndex());
                        outerEnumNameIndex = outerConstants.addConstantUtf8(enumName);

                        // Add enum name index
                        enumNameIndexes.add(outerEnumNameIndex);
                    }

                    // Key = le nom de la classe interne dans le
                    // pool de constantes de la classe externe
                    outerClassFile.getSwitchMaps().put(
                            fieldName, enumNameIndexes);

                    index -= 3;
                }
            }
            catch (Exception e)
            {
                assert ExceptionUtil.printStackTrace(e);
                method.setContainsError(true);
        }
        }
    }

    private static Field searchField(
            ClassFile classFile, ConstantNameAndType cnat)
    {
        Field[] fields = classFile.getFields();
        int i = fields.length;

        Field field;
        while (i-- > 0)
        {
            field = fields[i];

            if (field.getNameIndex() == cnat.getNameIndex() &&
                    field.getDescriptorIndex() == cnat.getSignatureIndex()) {
                return field;
            }
        }

        return null;
    }

    private static void checkUnicityOfFieldNames(ClassFile classFile)
    {
        Field[] fields = classFile.getFields();

        ConstantPool constants = classFile.getConstantPool();
        Map<String, List<Field>> map =
                new HashMap<>();

        // Populate map
        int i = fields.length;
        while (i-- > 0)
        {
            Field field = fields[i];

            if ((field.getAccessFlags() & (Const.ACC_PUBLIC|Const.ACC_PROTECTED)) != 0) {
                continue;
            }

            String name = constants.getConstantUtf8(field.getNameIndex());

            map.computeIfAbsent(name, k -> new ArrayList<>(5)).add(field);
        }

        // Check unicity
        Iterator<String> iteratorName = map.keySet().iterator();
        String name;
        List<Field> list;
        int j;
        Field field;
        String newName;
        int newNameIndex;
        while (iteratorName.hasNext())
        {
            name = iteratorName.next();
            list = map.get(name);

            j = list.size();
            if (j < 2) {
                continue;
            }

            // Change attribute names;
            while (j-- > 0)
            {
                field = list.get(j);
                int fieldDescriptorIndex = field.getSignatureIndex();
                // Generate new attribute names
                newName = FieldNameGenerator.generateName(
                        constants.getConstantUtf8(fieldDescriptorIndex),
                        constants.getConstantUtf8(field.getNameIndex()));
                // Add new constant string
                newNameIndex = constants.addConstantUtf8(newName);
                renameMatchingFieldReferences(
                        classFile, field.getNameIndex(), field.getDescriptorIndex(), newNameIndex);
                // Update name index
                field.setNameIndex(newNameIndex);
            }
        }
    }

    private static void renameMatchingFieldReferences(
            ClassFile classFile, int oldNameIndex, int descriptorIndex, int newNameIndex)
    {
        ConstantPool constants = classFile.getConstantPool();
        for (int i = constants.size() - 1; i >= 0; i--)
        {
            Constant constant = constants.get(i);
            if (!(constant instanceof ConstantFieldref cfr)
                    || cfr.getClassIndex() != classFile.getThisClassIndex()) {
                continue;
            }
            ConstantNameAndType cnat =
                    constants.getConstantNameAndType(cfr.getNameAndTypeIndex());
            if (cnat.getNameIndex() == oldNameIndex
                    && cnat.getSignatureIndex() == descriptorIndex) {
                int nameAndTypeIndex = constants.addConstantNameAndType(
                        newNameIndex, descriptorIndex);
                cfr.setNameAndTypeIndex(nameAndTypeIndex);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static void checkUnicityOfFieldrefNames(ClassFile classFile)
    {
        ConstantPool constants = classFile.getConstantPool();

        // Popuplate array
        int i = constants.size();
        Object[] array = new Object[i];

        Constant constant;
        ConstantFieldref cfr;
        while (i-- > 0)
        {
            constant = constants.get(i);

            if (!(constant instanceof ConstantFieldref)) {
                continue;
            }

            cfr = (ConstantFieldref)constant;
            Map<String, List<ConstantNameAndType>> map =
                    (Map<String, List<ConstantNameAndType>>)array[cfr.getClassIndex()];

            if (map == null)
            {
                map = new HashMap<>();
                array[cfr.getClassIndex()] = map;
            }

            ConstantNameAndType cnat =
                    constants.getConstantNameAndType(cfr.getNameAndTypeIndex());
            String name = constants.getConstantUtf8(cnat.getNameIndex());
            List<ConstantNameAndType> list = map.get(name);

            if (list != null)
            {
                if (list.get(0).getSignatureIndex() != cnat.getSignatureIndex())
                {
                    // Same name and different signature
                    list.add(cnat);
                }
            }
            else
            {
                list = new ArrayList<>(5);
                map.put(name, list);
                list.add(cnat);
            }
        }

        // For each class in constant pool, check unicity of name of 'Fieldref'
        i = array.length;
        Map<String, List<ConstantNameAndType>> map;
        Iterator<String> iterator;
        String name;
        List<ConstantNameAndType> list;
        int k;
        ConstantNameAndType cnat;
        String signature;
        String newName;
        while (i-- > 0)
        {
            if (array[i] == null) {
                continue;
            }

            map = (Map<String, List<ConstantNameAndType>>)array[i];

            iterator = map.keySet().iterator();
            while (iterator.hasNext())
            {
                name = iterator.next();
                list = map.get(name);

                k = list.size();
                if (k < 2) {
                    continue;
                }

                while (k-- > 0)
                {
                    cnat = list.get(k);
                    signature = constants.getConstantUtf8(cnat.getSignatureIndex());
                    newName = FieldNameGenerator.generateName(signature, name);
                    cnat.setNameIndex(constants.addConstantUtf8(newName));
                }
            }
        }
    }

    private static void checkAssertionsDisabledField(ClassFile classFile)
    {
        ConstantPool constants = classFile.getConstantPool();
        Field[] fields = classFile.getFields();

        int i = fields.length;
        Field field;
        String name;
        while (i-- > 0)
        {
            field = fields[i];

            if ((field.getAccessFlags() &
                    (Const.ACC_PUBLIC|Const.ACC_PROTECTED|
                            Const.ACC_PRIVATE|Const.ACC_SYNTHETIC|
                            Const.ACC_STATIC|Const.ACC_FINAL))
                    != (Const.ACC_STATIC|Const.ACC_FINAL) || field.getValueAndMethod() == null) {
                continue;
            }

            name = constants.getConstantUtf8(field.getNameIndex());
            if (! "$assertionsDisabled".equals(name)) {
                continue;
            }

            field.setAccessFlags(field.getAccessFlags() | Const.ACC_SYNTHETIC);
        }
    }

    private static boolean hasAAccessorMethodName(ClassFile classFile, Method method)
    {
        String methodName =
                classFile.getConstantPool().getConstantUtf8(method.getNameIndex());

        if (! methodName.startsWith("access$")) {
            return false;
        }

        int i = methodName.length();

        while (i-- > "access$".length())
        {
            if (! Character.isDigit(methodName.charAt(i))) {
                return false;
            }
        }

        return true;
    }

    private static boolean hasAEclipseSwitchTableMethodName(
            ClassFile classFile, Method method)
    {
        String methodName =
                classFile.getConstantPool().getConstantUtf8(method.getNameIndex());

        if (! methodName.startsWith("$SWITCH_TABLE$")) {
            return false;
        }

        String methodDescriptor =
                classFile.getConstantPool().getConstantUtf8(method.getDescriptorIndex());

        return "()[I".equals(methodDescriptor);
    }

    /** Parse Eclipse SwitchTable method
     * static int[] $SWITCH_TABLE$basic$data$TestEnum$enum1()
     * {
     *   if($SWITCH_TABLE$basic$data$TestEnum$enum1 != null)
     *     return $SWITCH_TABLE$basic$data$TestEnum$enum1;
     *   int[] ai = new int[enum1.values().length];
     *   try { ai[enum1.A.ordinal()] = 1; } catch(NoSuchFieldError _ex) { }
     *   try { ai[enum1.B.ordinal()] = 2; } catch(NoSuchFieldError _ex) { }
     *   return $SWITCH_TABLE$basic$data$TestEnum$enum1 = ai;
     * }
     *
     * and parse DEX SwitchTable method
     * static int[] $SWITCH_TABLE$gr$androiddev$FuelPrices$StaticTools$LocationProvider()
     * {
     *   int[] local0 = $SWITCH_TABLE$gr$androiddev$FuelPrices$StaticTools$LocationProvider;
     *   if (local0 != null)
     *     return local0;
     *   int array = new int[StaticTools$LocationProvider.values().length()];
     *   try { array[StaticTools$LocationProvider.ANY.ordinal()] = 2; } catch (java/lang/NoSuchFieldError) --> 73
     *   try { array[StaticTools$LocationProvider.BESTOFBOTH.ordinal()] = 1; } catch (java/lang/NoSuchFieldError) --> 69
     *   try { array[StaticTools$LocationProvider.GPS.ordinal()] = 3; } catch (java/lang/NoSuchFieldError) --> 64
     *   try { array[StaticTools$LocationProvider.NETWORK.ordinal()] = 4; } catch (java/lang/NoSuchFieldError) --> 59
     *   $SWITCH_TABLE$gr$androiddev$FuelPrices$StaticTools$LocationProvider = array;
     *   return array;
     *   59: catch (java/lang/NoSuchFieldError) {}
     *   64: catch (java/lang/NoSuchFieldError) {}
     *   69: catch (java/lang/NoSuchFieldError) {}
     *   73: catch (java/lang/NoSuchFieldError) {}
     * }
     */
    private static void parseEclipseOrDexSwitchTableMethod(
            ClassFile classFile, Method method)
    {
        List<Instruction> list = method.getInstructions();
        int length = list.size();

        if (length >= 6 &&
                list.get(0).getOpcode() == ByteCodeConstants.DUPSTORE &&
                list.get(1).getOpcode() == ByteCodeConstants.IFXNULL &&
                list.get(2).getOpcode() == ByteCodeConstants.XRETURN &&
                list.get(3).getOpcode() == Const.POP &&
                list.get(4).getOpcode() == Const.ASTORE)
        {
            // Eclipse pattern
            ConstantPool constants = classFile.getConstantPool();
            List<Integer> enumNameIndexes = new ArrayList<>();

            Instruction instruction;
            ConstantFieldref cfr;
            ConstantNameAndType cnat;
            for (int index=5+2; index<length; index+=3)
            {
                instruction = list.get(index-2);

                if (instruction.getOpcode() != ByteCodeConstants.ARRAYSTORE ||
                        list.get(index-1).getOpcode() != Const.GOTO ||
                        list.get(index).getOpcode() != Const.POP) {
                    break;
                }

                ArrayStoreInstruction arrayStore = (ArrayStoreInstruction) instruction;
                int caseValue = readSwitchMapCaseValue(arrayStore.getValueref());

                instruction = arrayStore.getIndexref();

                if (instruction.getOpcode() != Const.INVOKEVIRTUAL) {
                    break;
                }

                instruction = ((Invokevirtual)instruction).getObjectref();

                if (instruction.getOpcode() != Const.GETSTATIC) {
                    break;
                }

                cfr = constants.getConstantFieldref(((GetStatic)instruction).getIndex());
                cnat = constants.getConstantNameAndType(
                        cfr.getNameAndTypeIndex());

                // Add enum name index
                putSwitchMapEntry(enumNameIndexes, caseValue, cnat.getNameIndex());
            }

            classFile.getSwitchMaps().put(
                    constants.getConstantUtf8(method.getNameIndex()), enumNameIndexes);
        }
        else if (length >= 7 &&
                list.get(0).getOpcode() == Const.ASTORE &&
                list.get(1).getOpcode() == ByteCodeConstants.IFXNULL &&
                list.get(2).getOpcode() == ByteCodeConstants.XRETURN &&
                list.get(3).getOpcode() == Const.ASTORE &&
                list.get(4).getOpcode() == ByteCodeConstants.ARRAYSTORE)
        {
            // Dalvik pattern
            ConstantPool constants = classFile.getConstantPool();
            List<Integer> enumNameIndexes = new ArrayList<>();

            Instruction instruction;
            ConstantFieldref cfr;
            ConstantNameAndType cnat;
            for (int index=4; index<length; index++)
            {
                instruction = list.get(index);

                if (instruction.getOpcode() != ByteCodeConstants.ARRAYSTORE) {
                    break;
                }

                ArrayStoreInstruction arrayStore = (ArrayStoreInstruction) instruction;

                instruction = arrayStore.getIndexref();

                if (instruction.getOpcode() != Const.INVOKEVIRTUAL) {
                    break;
                }

                instruction = ((Invokevirtual)instruction).getObjectref();

                if (instruction.getOpcode() != Const.GETSTATIC) {
                    break;
                }

                cfr = constants.getConstantFieldref(((GetStatic)instruction).getIndex());
                cnat = constants.getConstantNameAndType(
                        cfr.getNameAndTypeIndex());

                // Add enum name index in assignment order for DEX switch tables.
                enumNameIndexes.add(cnat.getNameIndex());
            }

            classFile.getSwitchMaps().put(
                    constants.getConstantUtf8(method.getNameIndex()), enumNameIndexes);
        }
    }

    private static int readSwitchMapCaseValue(Instruction instruction) {
        if (instruction instanceof IConst iConst) {
            return iConst.getValue();
        }
        return -1;
    }

    private static void putSwitchMapEntry(List<Integer> enumNameIndexes, int caseValue, int nameIndex) {
        if (caseValue > 0) {
            while (enumNameIndexes.size() < caseValue) {
                enumNameIndexes.add(0);
            }
            enumNameIndexes.set(caseValue - 1, nameIndex);
        } else {
            enumNameIndexes.add(nameIndex);
        }
    }

    private static void preAnalyzeMethods(ClassFile classFile)
    {
        VariableNameGenerator variableNameGenerator =
                classFile.getVariableNameGenerator();
        int outerThisFieldrefIndex = 0;

        if (classFile.isRecord())
        {
            preAnalyzeRecord(classFile);
        }

        for (final Method method : classFile.getMethods())
        {
            try
            {
                if (method.getCode() == null)
                {
                    if ((method.getAccessFlags() &
                            (Const.ACC_SYNTHETIC|Const.ACC_BRIDGE)) == 0)
                    {
                        // Create missing local variable table
                        LocalVariableAnalyzer.analyze(
                                classFile, method, variableNameGenerator, null, null);
                    }
                }
                else
                {
                    outerThisFieldrefIndex = preAnalyzeSingleMethod(classFile, variableNameGenerator, outerThisFieldrefIndex, method);
                }
            }
            catch (Exception e)
            {
                assert ExceptionUtil.printStackTrace(e);
                method.setContainsError(true);
                LocalVariableAnalyzer.nameParameters(classFile, method, variableNameGenerator);
            }
        }

        if (outerThisFieldrefIndex != 0) {
            analyzeOuterReferences(classFile, outerThisFieldrefIndex);
        }
    }

    private static void preAnalyzeRecord(ClassFile classFile) {
        classFile.setMethods(RecordHelper.removeImplicitDefaultRecordMethods(classFile));
        Record attributeRecord = classFile.getAttributeRecord();
        List<RecordComponent> recordComponents = new ArrayList<>();
        for (RecordComponentInfo recordComponentInfo : attributeRecord.getComponents())
        {
            int index = recordComponentInfo.getIndex();
            int descriptorIndex = recordComponentInfo.getDescriptorIndex();
            ConstantPool cp = classFile.getConstantPool();
            String name = cp.getConstantUtf8(index);
            String signature = cp.getConstantUtf8(descriptorIndex);
            List<AnnotationEntry> annotationEntries = new ArrayList<>();
            for (Attribute attribute : recordComponentInfo.getAttributes())
            {
                if (attribute instanceof Signature genericSignature) {
                    signature = cp.getConstantUtf8(genericSignature.getSignatureIndex());
                }
                if (attribute.getTag() == Const.ATTR_RUNTIME_VISIBLE_ANNOTATIONS
                 || attribute.getTag() == Const.ATTR_RUNTIME_INVISIBLE_ANNOTATIONS)
                {
                    Annotations annotations = (Annotations) attribute;
                    Collections.addAll(annotationEntries, annotations.getAnnotationEntries());
                }
            }
            recordComponents.add(new RecordComponent(annotationEntries, name, signature));
        }
        classFile.setRecordComponents(recordComponents.toArray(RecordComponent[]::new));
        // Records cannot declare extra instance fields, but may declare static fields
        // (and the synthetic $assertionsDisabled flag used by assert reconstruction).
        Field[] staticFields = Arrays.stream(classFile.getFields())
                .filter(f -> (f.getAccessFlags() & Const.ACC_STATIC) != 0)
                .toArray(Field[]::new);
        classFile.setFields(staticFields);
    }

    public static int preAnalyzeSingleMethod(ClassFile classFile, VariableNameGenerator variableNameGenerator, int outerThisFieldrefIndex, final Method method) {
        // Build instructions
        List<Instruction> list = new ArrayList<>();
        List<Instruction> listForAnalyze = new ArrayList<>();

        method.resetCodeExceptions();
        InstructionListBuilder.build(
                classFile, method, list, listForAnalyze);
        method.setInstructions(list);

        if ((method.getAccessFlags() & (Const.ACC_PUBLIC|Const.ACC_PROTECTED|Const.ACC_PRIVATE|Const.ACC_STATIC)) == Const.ACC_STATIC &&
                hasAAccessorMethodName(classFile, method))
        {
            PreIncReconstructor.reconstruct(list);
            PostIncReconstructor.reconstruct(list);
            DupStoreThisReconstructor.reconstruct(list);
            // Recherche des accesseurs
            AccessorAnalyzer.analyze(classFile, method);
            // Setup access flag : JDK 1.4 not set synthetic flag...
            method.setAccessFlags(method.getAccessFlags() | Const.ACC_SYNTHETIC);
        }
        else if ((method.getAccessFlags() &
                (Const.ACC_SYNTHETIC|Const.ACC_BRIDGE)) == 0 || method.isLambda(classFile.getConstantPool()))
        {
            // Create missing local variable table
            LocalVariableAnalyzer.analyze(
                    classFile, method, variableNameGenerator, list, listForAnalyze);

            // Recherche du numéro de l'attribut contenant la reference
            // de la classe externe
            outerThisFieldrefIndex = searchOuterThisFieldrefIndex(
                    classFile, method, list, outerThisFieldrefIndex);
        }
        else if ((method.getAccessFlags() & (Const.ACC_STATIC|Const.ACC_SYNTHETIC))
                == (Const.ACC_STATIC|Const.ACC_SYNTHETIC) &&
                hasAEclipseSwitchTableMethodName(classFile, method))
        {
            // Parse "static int[] $SWITCH_TABLE$...()" method
            parseEclipseOrDexSwitchTableMethod(classFile, method);
        }
        return outerThisFieldrefIndex;
    }

    private static void analyzeMethods(
            ReferenceMap referenceMap,
            Map<String, ClassFile> innerClassesMap,
            ClassFile classFile)
    {
        Method[] methods = classFile.getMethods();

        // Initialisation du reconstructeur traitant l'acces des champs et
        // méthodes externes si la classe courante est une classe interne ou
        // si elle contient des classes internes
        OuterReferenceReconstructor outerReferenceReconstructor =
                innerClassesMap != null ?
                        new OuterReferenceReconstructor(innerClassesMap, classFile) : null;

        for (final Method method : methods)
        {
            if ((method.getAccessFlags() & (Const.ACC_SYNTHETIC|Const.ACC_BRIDGE)) != 0
                    && !method.isLambda(classFile.getConstantPool()) ||
                    method.getCode() == null ||
                    method.containsError()) {
                continue;
            }

            try
            {
                if (method.isLambda(classFile.getConstantPool()) && method.getFastNodes() != null) {
                    // The lambda was analyzed where it is created, which changed its instructions (the tests were inverted):
                    // they are built again from the bytecode
                    preAnalyzeSingleMethod(classFile, classFile.getVariableNameGenerator(), -1, method);
                }
                analyzeSingleMethod(referenceMap, classFile, outerReferenceReconstructor, method);
            }
            catch (Exception e)
            {
                assert ExceptionUtil.printStackTrace(e);
                method.setContainsError(true);
            }
        }

        finishLambdas(classFile, methods);

        // Recherche des initialisations des attributs statiques Enum
        InitDexEnumFieldsReconstructor.reconstruct(classFile);
        // Recherche des initialisations des attributs statiques
        InitStaticFieldsReconstructor.reconstruct(classFile);
        // Recherche des initialisations des attributs d'instance
        InitInstanceFieldsReconstructor.reconstruct(classFile);

        postAnalyzeMethods(classFile, methods);
    }

    private static void finishLambdas(ClassFile classFile, Method[] methods) {
        // The useless variables of the lambdas were kept for their second analysis
        for (final Method method : methods) {
            if (method.isLambda(classFile.getConstantPool()) && method.getLocalVariables() != null) {
                method.getLocalVariables().removeUselessLocalVariables();
            }
        }

        // The names of the variables captured by lambdas are only final once their enclosing method is analyzed
        for (final Method method : methods) {
            if (!method.isLambda(classFile.getConstantPool()) && !method.containsError()
                    && method.getLocalVariables() != null) {
                LambdaCaptureNameReconstructor.reconstruct(classFile, method);
            }
        }
    }

    private static void postAnalyzeMethods(ClassFile classFile, Method[] methods) {
        for (final Method method : methods)
        {
            if ((method.getAccessFlags() & Const.ACC_SYNTHETIC) != 0
                    && !method.isLambda(classFile.getConstantPool()) ||
                    (method.getAccessFlags() & Const.ACC_BRIDGE) != 0 ||
                    method.getCode() == null ||
                    method.getFastNodes() == null ||
                    method.containsError()) {
                continue;
            }
            postAnalyzeSingleMethod(classFile, method);
        }
    }

    public static void analyzeSingleMethod(ReferenceMap referenceMap, ClassFile classFile, OuterReferenceReconstructor outerReferenceReconstructor, final Method method) {
        List<Instruction> list = method.getInstructions();

        if (method.getEnclosingInstanceParameterIndex() >= 0) {
            new ReplaceOuterReferenceVisitor(Const.ALOAD, method.getEnclosingInstanceParameterIndex(),
                    OuterReferenceReconstructor.createOuterThisInstructionIndex(classFile)).visit(list);
        }
        // Reconstruct access to outer fields and methods
        if (outerReferenceReconstructor != null) {
            outerReferenceReconstructor.reconstruct(method, list);
        }
        // Re-construct 'new' instruction
        NewInstructionReconstructor.reconstruct(classFile, method, list);
        SimpleNewInstructionReconstructor.reconstruct(classFile, method, list);
        // Reconstruction des instructions de pre-incrementation non entier
        PreIncReconstructor.reconstruct(list);
        // Reconstruction des instructions de post-incrementation non entier
        PostIncReconstructor.reconstruct(list);
        // Reconstruction du mot clé '.class' pour le JDK 1.1.8 - A
        DotClass118AReconstructor.reconstruct(
                referenceMap, classFile, list);
        // Reconstruction du mot clé '.class' pour le JDK 1.4
        DotClass14Reconstructor.reconstruct(
                referenceMap, classFile, method, list);
        // Remove unused pop instruction
        removeUnusedPopInstruction(list);
        // Transformation des tests sur des types 'long' et 'double'
        transformTestOnLongOrDouble(list);
        // Set constant type of "String.indexOf(...)" methods
        setConstantTypeInStringIndexOfMethods(classFile, list);
        // Switches on strings compiled by ECJ, before the copy of a string held in the first slot of a static method
        // is taken for a copy of "this", and before their instructions are turned into assignments
        if (classFile.getMajorVersion() >= Const.MAJOR_1_7) {
            EcjStringSwitchReconstructor.reconstruct(classFile, method, list);
        }
        // Elimine la séquence DupStore(this) ... DupLoad() ... DupLoad().
        // Cette operation doit être executee avant
        // 'AssignmentInstructionReconstructor'.
        DupStoreThisReconstructor.reconstruct(list);
        // Reconstruction des affectations multiples
        // Cette operation doit être executee avant
        // 'InitArrayInstructionReconstructor', 'TernaryOpReconstructor'
        // et la construction des instructions try-catch et finally.
        // Cette operation doit être executee après 'DupStoreThisReconstructor'.
        AssignmentInstructionReconstructor.reconstruct(list);
        // Elimine les doubles casts et ajoute des casts devant les
        // constantes numeriques si necessaire.
        CheckCastAndConvertInstructionVisitor.visit(
                classFile, method, list);
        // Reconstruction du pattern a.new A(...)
        DotNewReconstructor.reconstruct(classFile, list);
        // Reconstruction du pattern a.super(...)
        DotSuperReconstructor.reconstruct(classFile, list);

        // Build fast instructions
        List<Instruction> fastList =
                new ArrayList<>(list);
        method.setFastNodes(fastList);
        if (classFile.getMajorVersion() >= Const.MAJOR_1_7) {
            EcjTryWithResourcesReconstructor.reconstruct(classFile, method, fastList);
        }
        if (classFile.getMajorVersion() >= Const.MAJOR_11) {
            TryWithResourcesReconstructor.reconstruct(classFile, method, fastList);
        }
        if (classFile.getMajorVersion() >= Const.MAJOR_16) {
            PatternMatchingReconstructor.reconstruct(classFile, method, fastList);
        }
        if (classFile.getMajorVersion() >= Const.MAJOR_21) {
            PatternSwitchReconstructor.reconstructCases(classFile, method, fastList);
        }

        // DEBUG //
        //ConstantPool debugConstants = classFile.getConstantPool();
        //String debugMethodName = debugConstants.getConstantUtf8(method.nameIndex);
        // DEBUG //
        FastInstructionListBuilder.build(
                referenceMap, classFile, method, fastList);

        // Ajout des déclarations des variables locales temporaires
        DupLocalVariableAnalyzer.declare(classFile, method, fastList);
        PatternSwitchReconstructor.reconstruct(classFile, method, fastList);
        new ReplaceBooleanTernaryVisitor(classFile, method.getLocalVariables()).visit(fastList);
        new ReplaceRedundantCastVisitor(classFile, method.getLocalVariables(), method).visit(fastList);
        new ReplaceBoxingVisitor(classFile, method.getLocalVariables()).visit(fastList);
        new AddWildcardCastVisitor(classFile, method).visit(fastList);
        if (!method.getTryResources().isEmpty() && !TryWithResourcesReconstructor.wrap(method, fastList)) {
            method.setContainsError(true);
        }
    }


    public static void postAnalyzeSingleMethod(ClassFile classFile, final Method method) {
        try
        {
            // Remove empty and enum super call
            analyseAndModifyConstructors(classFile, method);
            // Check line number of 'return'
            ReturnLineNumberAnalyzer.check(method);
            // Remove last instruction 'return'
            removeLastReturnInstruction(method);
        }
        catch (Exception e)
        {
            assert ExceptionUtil.printStackTrace(e);
            method.setContainsError(true);
        }
    }

    private static int searchOuterThisFieldrefIndex(
            ClassFile classFile, Method method,
            List<Instruction> list, int outerThisFieldrefIndex)
    {
        // Is classFile an inner class ?
        if (!classFile.isAInnerClass() || classFile.isStatic()) {
            return 0;
        }

        ConstantPool constants = classFile.getConstantPool();

        // Is method a constructor ?
        if (method.getNameIndex() != constants.getInstanceConstructorIndex()) {
            return outerThisFieldrefIndex;
        }

        // Is parameters counter greater than 0 ?
        // Generic signatures can omit the synthetic enclosing-instance parameter.
        String methodDescriptor = constants.getConstantUtf8(method.getDescriptorIndex());

        if (methodDescriptor.charAt(1) == ')') {
            return 0;
        }

        // Search instruction 'PutField(#, ALoad(1))' before super <init>
        // method call.
        for (Instruction instruction : list)
        {
            if (instruction.getOpcode() == Const.PUTFIELD)
            {
                // Is '#' equals to 'outerThisFieldIndex' ?
                PutField pf = (PutField)instruction;

                if (pf.getObjectref().getOpcode() == Const.ALOAD &&
                        pf.getValueref().getOpcode() == Const.ALOAD &&
                        ((ALoad)pf.getObjectref()).getIndex() == 0 &&
                        ((ALoad)pf.getValueref()).getIndex() == 1 && (outerThisFieldrefIndex == 0 ||
                        pf.getIndex() == outerThisFieldrefIndex) && isEnclosingInstanceField(classFile, pf)) {
                    return pf.getIndex();
                }
            }
            else if (instruction.getOpcode() == Const.INVOKESPECIAL)
            {
                // Is a call to "this()" in constructor ?
                Invokespecial is = (Invokespecial)instruction;
                ConstantCP cmr = constants.getConstantMethodref(is.getIndex());
                if (cmr.getClassIndex() == classFile.getThisClassIndex())
                {
                    ConstantNameAndType cnat =
                            constants.getConstantNameAndType(cmr.getNameAndTypeIndex());
                    if (cnat.getNameIndex() == constants.getInstanceConstructorIndex())
                    {
                        return outerThisFieldrefIndex;
                    }
                }
            }
        }

        // Instruction 'PutField' not found
        return 0;
    }

    private static boolean isEnclosingInstanceField(ClassFile classFile, PutField putField) {
        ConstantPool constants = classFile.getConstantPool();
        ConstantFieldref fieldref = constants.getConstantFieldref(putField.getIndex());
        ConstantNameAndType nameAndType = constants.getConstantNameAndType(fieldref.getNameAndTypeIndex());
        String fieldName = constants.getConstantUtf8(nameAndType.getNameIndex());
        String fieldDescriptor = constants.getConstantUtf8(nameAndType.getSignatureIndex());
        return !fieldName.startsWith("val$")
                && fieldDescriptor.equals(classFile.getOuterClass().getInternalClassName());
    }

    /** Traitement des references externes des classes internes. */
    private static void analyzeOuterReferences(
            ClassFile classFile, int outerThisFieldrefIndex)
    {
        Method[] methods = classFile.getMethods();

        // Recherche de l'attribut portant la reference vers la classe
        // externe.
        ConstantPool constants = classFile.getConstantPool();
        ConstantFieldref cfr = constants.getConstantFieldref(outerThisFieldrefIndex);

        if (cfr.getClassIndex() == classFile.getThisClassIndex())
        {
            ConstantNameAndType cnat =
                    constants.getConstantNameAndType(cfr.getNameAndTypeIndex());
            for (Field field : classFile.getFields())
            {
                if (field.getNameIndex() == cnat.getNameIndex() &&
                        field.getDescriptorIndex() == cnat.getSignatureIndex())
                {
                    classFile.setOuterThisField(field);
                    // Ensure outer this field is a synthetic field.
                    field.setAccessFlags(field.getAccessFlags() | Const.ACC_SYNTHETIC);
                    break;
                }
            }
        }

        List<Instruction> list;
        int listLength;
        for (final Method method : methods)
        {
            if (method.getCode() == null || method.containsError()) {
                continue;
            }

            list = method.getInstructions();

            if (list == null) {
                continue;
            }

            listLength = list.size();

            if (method.getNameIndex() == constants.getInstanceConstructorIndex())
            {
                Instruction instruction;
                // Remove PutField instruction with index = outerThisFieldrefIndex
                // in constructors
                for (int index=0; index<listLength; index++)
                {
                    instruction = list.get(index);

                    if (instruction.getOpcode() == Const.PUTFIELD &&
                            ((PutField)instruction).getIndex() == outerThisFieldrefIndex)
                    {
                        list.remove(index);
                        break;
                    }
                }
            }
        }
    }

    /**
     * 1) Retrait de la sequence suivante pour les constructeurs :
     *    Invokespecial(ALoad 0, <init>, [ ])
     * 2) Store super constructor parameter count to display anonymous
     *    class instanciation
     * 3) Store outer parameter position on field for inner and anonymous classes
     */
    private static void analyseAndModifyConstructors(
            ClassFile classFile, Method method)
    {
        ConstantPool constants = classFile.getConstantPool();

        if (method.getNameIndex() == constants.getInstanceConstructorIndex())
        {
            List<Instruction> list = method.getFastNodes();
            analyzeCapturedFields(classFile, list);

            Instruction instruction;
            while (!list.isEmpty())
            {
                instruction = list.get(0);

                if (instruction.getOpcode() == Const.INVOKESPECIAL)
                {
                    Invokespecial is = (Invokespecial)instruction;

                    if (is.getObjectref().getOpcode() == Const.ALOAD &&
                            ((ALoad)is.getObjectref()).getIndex() == 0)
                    {
                        ConstantCP cmr = constants.getConstantMethodref(is.getIndex());
                        ConstantNameAndType cnat =
                                constants.getConstantNameAndType(cmr.getNameAndTypeIndex());

                        if (cnat.getNameIndex() == constants.getInstanceConstructorIndex())
                        {
                            if (cmr.getClassIndex() == classFile.getSuperClassIndex())
                            {
                                List<Instruction> args = is.getArgs();
                                int count = args.size();

                                method.setSuperConstructorParameterCount(count);

                                if ((classFile.getAccessFlags() & Const.ACC_ENUM) != 0)
                                {
                                    if (count == 2)
                                    {
                                        // Retrait de l'appel du constructeur s'il
                                        // n'a que les deux paramètres standard.
                                        list.remove(0);
                                    }
                                } else if (count == 0)
                                {
                                    // Retrait de l'appel du constructeur s'il
                                    // n'a aucun parametre, sauf s'il est préfixé comme
                                    // dans a.super()
                                    if (is.getPrefix() == null) {
                                        list.remove(0);
                                    }
                                } else if (count == 1 && args.get(0).getOpcode() == Const.ACONST_NULL
                                        && isSyntheticAccessConstructor(classFile, cnat)) {
                                    list.remove(0);
                                } else if (args.get(0).getOpcode() == ByteCodeConstants.OUTERTHIS)
                                {
                                    GetStatic getStatic = (GetStatic) args.get(0);
                                    ConstantFieldref fieldref = constants.getConstantFieldref(getStatic.getIndex());
                                    int nameAndTypeIndex = fieldref.getNameAndTypeIndex();
                                    ConstantNameAndType nameAndType = constants.getConstantNameAndType(nameAndTypeIndex);
                                    String name = constants.getConstantUtf8(nameAndType.getNameIndex());
                                    String suffix = "$" + classFile.getClassName() + ";";
                                    String internalName = classFile.getInternalClassName();
                                    if (count == 1 && "this".equals(name) && internalName.endsWith(suffix)
                                            || count > 1 && args.get(count - 1).getOpcode() == Const.ACONST_NULL
                                                    && isSyntheticAccessConstructor(classFile, cnat)) {
                                        list.remove(0);
                                    }
                                } else if (count > 1 && args.get(count - 1).getOpcode() == Const.ACONST_NULL
                                        && isSyntheticAccessConstructor(classFile, cnat)) {
                                    args.remove(count - 1);
                                }
                            }

                            break;
                        }
                    }
                }

                // Retrait des instructions precedents l'appel au constructeur
                // de la classe mere.
                list.remove(0);
            }
        }
    }

    private static boolean isSyntheticAccessConstructor(ClassFile classFile, ConstantNameAndType cnat)
    {
        String signature = classFile.getConstantPool().getConstantUtf8(cnat.getSignatureIndex());
        if (!signature.endsWith(SYNTHETIC_ACCESS_CONSTRUCTOR_SUFFIX)) {
            return false;
        }
        String superClassName = classFile.getSuperClassName();
        ClassFile superClass = superClassName == null || classFile.getLoader() == null
                ? null : ClassFileDeserializer.deserialize(classFile.getLoader(), superClassName);
        if (superClass == null) {
            return true;
        }
        Method constructor = superClass.getMethod("<init>", signature);
        return constructor != null && (constructor.getAccessFlags() & Const.ACC_SYNTHETIC) != 0;
    }

    private static void analyzeCapturedFields(ClassFile classFile, List<Instruction> instructions) {
        for (Instruction instruction : instructions) {
            if (instruction instanceof PutField putField
                    && putField.getObjectref() instanceof ALoad receiver && receiver.getIndex() == 0) {
                analyzeCapturedField(classFile, putField);
            }
        }
    }

    private static void analyzeCapturedField(ClassFile classFile, PutField putField) {
        Instruction value = putField.getValueref();
        if (value.getOpcode() != ByteCodeConstants.LOAD && value.getOpcode() != Const.ALOAD
                && value.getOpcode() != Const.ILOAD) {
            return;
        }
        ConstantPool constants = classFile.getConstantPool();
        int slot = ((IndexInstruction) value).getIndex();
        ConstantFieldref fieldref = constants.getConstantFieldref(putField.getIndex());
        if (slot == 0 || fieldref.getClassIndex() != classFile.getThisClassIndex()) {
            return;
        }
        ConstantNameAndType nameAndType = constants.getConstantNameAndType(fieldref.getNameAndTypeIndex());
        Field field = classFile.getField(nameAndType.getNameIndex(), nameAndType.getSignatureIndex());
        if (field != null && isCapturedField(classFile, field)) {
            field.setAnonymousClassConstructorParameterIndex(slot - 1);
            field.setAccessFlags(field.getAccessFlags() | Const.ACC_SYNTHETIC);
        }
    }

    private static boolean isCapturedField(ClassFile classFile, Field field) {
        if ((field.getAccessFlags() & Const.ACC_SYNTHETIC) != 0) {
            return true;
        }
        // Before Java 5, captured fields could lack the synthetic access flag and
        // their constructor stores could follow the superclass constructor call.
        return classFile.getMajorVersion() < Const.MAJOR_1_5
                && classFile.getInternalAnonymousClassName() != null
                && (field.getAccessFlags() & Const.ACC_FINAL) != 0
                && classFile.getConstantPool().getConstantUtf8(field.getNameIndex()).startsWith("val$");
    }

    private static void removeLastReturnInstruction(Method method)
    {
        List<Instruction> list = method.getFastNodes();

        if (list != null)
        {
            int length = list.size();

            if (length > 0)
            {
                int lastOpCode = list.get(length-1).getOpcode();
                if (lastOpCode == Const.RETURN) {
                    list.remove(length-1);
                } else if (lastOpCode == FastConstants.LABEL) {
                    FastLabel fl = (FastLabel)list.get(length-1);
                    if (fl.getInstruction().getOpcode() == Const.RETURN) {
                        fl.setInstruction(null);
                    }
                }
            }
        }
    }

    public static void replaceStringBufferAndStringBuilder(
            ClassFile classFile, LocalVariables localVariables, List<Instruction> list)
    {
        new ReplaceStringBuxxxerVisitor(classFile, localVariables).visit(list);
        new ReplaceBooleanTernaryVisitor(classFile, localVariables).visit(list);
    }

    private static void removeUnusedPopInstruction(List<Instruction> list)
    {
        int index = list.size();

        Instruction instruction;
        while (index-- > 0)
        {
            instruction = list.get(index);
            if (instruction.getOpcode() == Const.POP &&
                      (((Pop)instruction).getObjectref().getOpcode() == Const.GETFIELD
                    || ((Pop)instruction).getObjectref().getOpcode() == Const.GETSTATIC
                    || ((Pop)instruction).getObjectref().getOpcode() == ByteCodeConstants.OUTERTHIS
                    || ((Pop)instruction).getObjectref().getOpcode() == Const.ALOAD
                    || ((Pop)instruction).getObjectref().getOpcode() == Const.ILOAD
                    || ((Pop)instruction).getObjectref().getOpcode() == ByteCodeConstants.LOAD)) {
                list.remove(index);
            }
        }
    }

    private static void transformTestOnLongOrDouble(List<Instruction> list)
    {
        int index = list.size();

        Instruction instruction;
        while (index-- > 0)
        {
            instruction = list.get(index);

            if (instruction.getOpcode() == ByteCodeConstants.IF)
            {
                IfInstruction ii = (IfInstruction)instruction;

                if ((ii.getCmp() == ByteCodeConstants.CMP_EQ
                  || ii.getCmp() == ByteCodeConstants.CMP_NE
                  || ii.getCmp() == ByteCodeConstants.CMP_LT
                  || ii.getCmp() == ByteCodeConstants.CMP_GE
                  || ii.getCmp() == ByteCodeConstants.CMP_GT
                  || ii.getCmp() == ByteCodeConstants.CMP_LE)
                  && ii.getValue().getOpcode() == ByteCodeConstants.BINARYOP)
                {
                    BinaryOperatorInstruction boi =
                            (BinaryOperatorInstruction)ii.getValue();
                    if ("<".equals(boi.getOperator()))
                    {
                        // Instruction 'boi' = ?CMP, ?CMPL or ?CMPG
                        list.set(index, new IfCmp(
                                ByteCodeConstants.IFCMP, ii.getOffset(),
                                ii.getLineNumber(), ii.getCmp(),
                                boi.getValue1(), boi.getValue2(), ii.getBranch()));
                    }
                }
            }
        }
    }

    private static void setConstantTypeInStringIndexOfMethods(
            ClassFile classFile, List<Instruction> list)
    {
        SetConstantTypeInStringIndexOfMethodsVisitor visitor =
                new SetConstantTypeInStringIndexOfMethodsVisitor(
                        classFile.getConstantPool());

        visitor.visit(list);
    }

    private static void analyzeEnum(ClassFile classFile)
    {
        ConstantPool constants = classFile.getConstantPool();
        String enumArraySignature = "[" + classFile.getInternalClassName();

        // Recherche du champ statique possedant un acces ACC_ENUM et un
        // type '[LenumXXXX;'
        Instruction instruction;
        for (Field field : classFile.getFields())
        {
            // Other synthetic fields may be initialized by methods of libraries, such as "$ENTRIES" of Kotlin
            if ((field.getAccessFlags() & (Const.ACC_SYNTHETIC|Const.ACC_ENUM)) == 0 ||
                    field.getValueAndMethod() == null ||
                    !isValuesArray(constants, field, enumArraySignature)) {
                continue;
            }

            instruction = field.getValueAndMethod().value();

            if (instruction instanceof Invokestatic is) {
                ConstantCP cmr = constants.getConstantMethodref(is.getIndex());
                ConstantNameAndType cnat = constants.getConstantNameAndType(cmr.getNameAndTypeIndex());
                String name = constants.getConstantUtf8(cnat.getNameIndex());
                String signature = constants.getConstantUtf8(cnat.getSignatureIndex());
                Method method = classFile.getMethod(name, signature);
                InitArrayInstructionReconstructor.reconstruct(method.getInstructions());
                if (method.getInstructions().get(0) instanceof ReturnInstruction returnInstruction) {
                    instruction = returnInstruction.getValueref();
                } else {
                    // Kotlin fills the array through a local variable
                    classFile.setEnumValues(storedValues(method.getInstructions()));
                    break;
                }
            }

            if (instruction.getOpcode() != ByteCodeConstants.INITARRAY &&
                    instruction.getOpcode() != ByteCodeConstants.NEWANDINITARRAY) {
                continue;
            }

            // Stockage des valeurs de l'enumeration
            classFile.setEnumValues(((InitArrayInstruction)instruction).getValues());
            break;
        }
    }

    private static boolean isValuesArray(ConstantPool constants, Field field, String enumArraySignature)
    {
        String fieldName = constants.getConstantUtf8(field.getNameIndex());
        return constants.getConstantUtf8(field.getDescriptorIndex()).equals(enumArraySignature)
                && List.of(StringConstants.ENUM_VALUES_ARRAY_NAME, StringConstants.ENUM_VALUES_ARRAY_NAME_ECLIPSE)
                        .contains(fieldName);
    }

    /** @return the elements stored by "T[] a = new T[n]; a[0] = X; ... return a;" */
    private static List<Instruction> storedValues(List<Instruction> instructions)
    {
        return instructions.stream()
                .filter(ArrayStoreInstruction.class::isInstance)
                .map(instruction -> ((ArrayStoreInstruction) instruction).getValueref())
                .toList();
    }
}
