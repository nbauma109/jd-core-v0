/**
 * Copyright (C) 2007-2019 Emmanuel Dupuy GPLv3
 * Copyright (C) 2026 Nicolas Baumann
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
package jd.core.process.writer;

import org.apache.bcel.Const;
import org.apache.bcel.classfile.ParameterAnnotationEntry;
import org.jd.core.v1.api.loader.Loader;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.SignatureFormatException;
import org.jd.core.v1.util.StringConstants;

import java.util.Set;

import jd.core.model.classfile.ClassFile;
import jd.core.model.classfile.ConstantPool;
import jd.core.model.classfile.LocalVariable;
import jd.core.model.classfile.Method;
import jd.core.model.reference.ReferenceMap;
import jd.core.printer.Printer;
import jd.core.util.CharArrayUtil;
import jd.core.util.SignatureUtil;
import jd.core.util.TypeNameUtil;

public final class SignatureWriter
{
    private SignatureWriter() {
    }

    /** The class whose header (extends, implements, type parameters) is being written, which does not see its own members */
    private static final ThreadLocal<ClassFile> TYPE_HEADER = new ThreadLocal<>();

    /**
     * The members of a class are in scope in its body, not in its header: {@code class A extends B<A.Member>}.
     * The names of the types written between this call and {@link #endTypeHeader()} are qualified accordingly.
     */
    public static void beginTypeHeader(ClassFile classFile)
    {
        TYPE_HEADER.set(classFile);
    }

    public static void endTypeHeader()
    {
        TYPE_HEADER.remove();
    }

    public static void writeTypeDeclaration(
            Loader loader, Printer printer, ReferenceMap referenceMap,
            ClassFile classFile, String signature)
    {
        char[] caSignature = signature.toCharArray();
        int length = caSignature.length;

        // Affichage du nom de type
        printer.printTypeDeclaration(
            classFile.getThisClassName(), classFile.getClassName());

        // Affichage des generics
        writeGenerics(
            loader, printer, referenceMap, classFile, caSignature, length, 0);
    }

    public static int writeConstructor(
            Loader loader, Printer printer, ReferenceMap referenceMap,
            ClassFile classFile, String signature, String descriptor)
    {
        char[] caSignature = signature.toCharArray();
        return writeSignature(
            loader, printer, referenceMap, classFile,
            caSignature, caSignature.length, 0, true, descriptor, false);
    }

    public static void writeMethodDeclaration(
            Set<String> keywordSet, Loader loader, Printer printer,
            ReferenceMap referenceMap, ClassFile classFile, Method method,
            String signature, boolean descriptorFlag, boolean lambda)
    {
        char[] caSignature = signature.toCharArray();
        int length = caSignature.length;
        ConstantPool constants = classFile.getConstantPool();
        boolean staticMethodFlag = method.isStatic();
        int index = 0;
        if (!lambda) {
            // Affichage des generics
            int newIndex = writeGenerics(
                    loader, printer, referenceMap, classFile,
                    caSignature, length, index);

            if (newIndex != index) {
                printer.print(' ');
                index = newIndex;
            }

            if (caSignature[index] != '(') {
                throw new SignatureFormatException(signature);
            }

            // pass '('
            index++;

            String internalClassName = classFile.getThisClassName();
            String descriptor = constants.getConstantUtf8(method.getDescriptorIndex());

            if (method.getNameIndex() == constants.getInstanceConstructorIndex())
            {
                printer.printConstructorDeclaration(internalClassName, classFile.getClassName(), descriptor);
            }
            else
            {

                newIndex = index;

                while (newIndex < length && caSignature[newIndex++] != ')') {
                    // search ')'
                }

                writeSignature(
                    loader, printer, referenceMap, classFile,
                    caSignature, length, newIndex, false, null, false);

                printer.print(' ');

                String methodName = constants.getConstantUtf8(method.getNameIndex());
                if (keywordSet.contains(methodName)) {
                    methodName = StringConstants.JD_METHOD_PREFIX + methodName;
                }

                if (staticMethodFlag) {
                    printer.printStaticMethodDeclaration(internalClassName, methodName, descriptor);
                } else {
                    printer.printMethodDeclaration(internalClassName, methodName, descriptor);
                }
            }
        }

        if ("<init>".equals(method.getName(constants)) && classFile.isRecord()) {
            return;
        }

        // Arguments
        // Constructeur des classes interne non static :
        // - var 1: outer this => ne pas generer de nom
        // Constructeur des Enum :
        // Descripteur:
        // - var 1: nom de la valeur => ne pas afficher
        // - var 2: index de la valeur => ne pas afficher
        // Signature:
        // - variableIndex = 1 + 1 + 1
        // Le premier parametre des méthodes non statiques est 'this'
        printer.print('(');

        int variableIndex = staticMethodFlag ? 0 : 1;
        int firstVisibleParameterIndex = 0;

        if (method.getNameIndex() == constants.getInstanceConstructorIndex()) {
            if ((classFile.getAccessFlags() & Const.ACC_ENUM) != 0) {
                if (descriptorFlag) {
                    firstVisibleParameterIndex = 2;
                } else {
                    variableIndex = 3;
                }
            } else if (classFile.isAInnerClass() && !classFile.isStatic()) {
                if (method.getAttributeSignature() != null) {
                    firstVisibleParameterIndex = 0;
                    variableIndex++;
                } else {
                    firstVisibleParameterIndex = 1;
                }
            }
        }

        // Parameter annotations
        ParameterAnnotationEntry[] invisibleParameterAnnotations = method.getInvisibleParameterAnnotations();
        ParameterAnnotationEntry[] visibleParameterAnnotations = method.getVisibleParameterAnnotations();
        int parameterIndex = 0;
        int varargsParameterIndex;

        if ((method.getAccessFlags() & Const.ACC_VARARGS) == 0)
        {
            varargsParameterIndex = Integer.MAX_VALUE;
        }
        else
        {
            varargsParameterIndex = SignatureUtil.getParameterSignatureCount(signature) - 1;
        }

        // javac gives no annotation entry to the parameters it adds to constructors, such as the enclosing
        // instance, the name and ordinal of an enum constant, or the captured variables of a local class
        int parameterCount = SignatureUtil.getParameterSignatureCount(signature);

        char firstChar;
        while (caSignature[index] != ')') {
            firstChar = caSignature[index];

            if (parameterIndex >= firstVisibleParameterIndex) {
                if (parameterIndex > firstVisibleParameterIndex) {
                    printer.print(", ");
                }

                // Affichage des annotations invisibles
                ParameterAnnotationEntry invisible = findParameterAnnotations(
                        invisibleParameterAnnotations, parameterIndex, parameterCount, firstVisibleParameterIndex);
                if (invisible != null) {
                    AnnotationWriter.writeParameterAnnotation(
                        loader, printer, referenceMap, classFile, invisible);
                }

                // Affichage des annotations visibles
                ParameterAnnotationEntry visible = findParameterAnnotations(
                        visibleParameterAnnotations, parameterIndex, parameterCount, firstVisibleParameterIndex);
                if (visible != null) {
                    AnnotationWriter.writeParameterAnnotation(
                        loader, printer, referenceMap, classFile, visible);
                }

                LocalVariable lv = null;

                // TODO Test à retirer. Ce test a été ajouté lors du codage
                // de la gestion des enum pour éviter un NullPointerException
                if (method.getLocalVariables() != null) {
                    lv = method.getLocalVariables().searchLocalVariableWithIndexAndOffset(variableIndex, 0);
                    if (lv != null && lv.hasFinalFlag()) {
                        printer.printKeyword("final");
                        printer.print(' ');
                    }
                }

                index = writeSignature(
                    loader, printer, referenceMap, classFile, caSignature,
                    length, index, false, null,
                    parameterIndex==varargsParameterIndex);

                if (lv != null) {
                    printer.print(' ');
                    if (lv.getNameIndex() == -1) {
                        printer.startOfError();
                        printer.print("???");
                        printer.endOfError();
                    } else {
                        printer.print(constants.getConstantUtf8(lv.getNameIndex()));
                    }
                } else {
                    printer.print(" arg");
                    printer.print(variableIndex);
                }
            } else {
                index = SignatureUtil.skipSignature(caSignature, length, index);
            }

            variableIndex += firstChar == 'D' || firstChar == 'J' ? 2 : 1;
            parameterIndex++;
        }

        printer.print(')');
    }

    private static int writeGenerics(
            Loader loader, Printer printer, ReferenceMap referenceMap,
            ClassFile classFile, char[] caSignature, int length, int index)
    {
        if (caSignature[index] == '<')
        {
            printer.print('<');
            index++;

            int endIndex;
            String templateName;
            int newIndex;
            String pendingToken = "";
            while (index < length)
            {
                endIndex = CharArrayUtil.indexOf(caSignature, ':', index);
                templateName = CharArrayUtil.substring(caSignature, index, endIndex);
                if (templateName.isEmpty()) {
                    pendingToken = " &";
                }
                printer.print(pendingToken);
                printer.print(templateName);
                index = endIndex + 1;

                // Mystere ...
                if (caSignature[index] == ':') {
                    index++;
                }

                newIndex = SignatureUtil.skipSignature(caSignature, length, index);

                if (!isObjectClass(caSignature, index, newIndex))
                {
                    printer.print(' ');
                    if (!templateName.isEmpty()) {
                        printer.printKeyword("extends");
                        printer.print(' ');
                    }
                    writeSignature(
                        loader, printer, referenceMap, classFile,
                        caSignature, length, index, false, null, false);
                }

                index = newIndex;

                if (caSignature[index] == '>') {
                    break;
                }

                pendingToken = ", ";
            }
            printer.print('>');
            index++;
        }

        return index;
    }

    public static int writeSignature(
            Loader loader, Printer printer, ReferenceMap referenceMap,
            ClassFile classFile, char[] caSignature, int length, int index)
    {
        return writeSignature(
            loader, printer, referenceMap, classFile,
            caSignature, length, index, false, null, false);
    }

    public static int writeSignature(
            Loader loader, Printer printer, ReferenceMap referenceMap,
            ClassFile classFile, String signature)
    {
        char[] caSignature = signature.toCharArray();
        return writeSignature(
            loader, printer, referenceMap, classFile,
            caSignature, caSignature.length, 0, false, null, false);
    }

    private static int writeSignature(
            Loader loader, Printer printer, ReferenceMap referenceMap,
            ClassFile classFile, char[] caSignature, int length, int index,
            boolean constructorFlag, String constructorDescriptor,
            boolean varargsFlag)
    {
        char c;
        int beginIndex;

        int dimensionLength;
        do {
            // Preparation de l'affichage des dimensions du tableau : '[[?' ou
            // '[L[?;'
            dimensionLength = 0;

            if (caSignature[index] == '[') {
                dimensionLength++;

                while (++index < length) {
                    if (caSignature[index] == 'L' && index + 1 < length && caSignature[index + 1] == '[') {
                        index++;
                        length--;
                    } else if (caSignature[index] != '[') {
                        break;
                    }
                    dimensionLength++;
                }
            }

            switch (caSignature[index]) {
            case 'B':
                printer.printKeyword("byte");
                index++;
                break;
            case 'C':
                printer.printKeyword("char");
                index++;
                break;
            case 'D':
                printer.printKeyword("double");
                index++;
                break;
            case 'F':
                printer.printKeyword("float");
                index++;
                break;
            case 'I':
                printer.printKeyword("int");
                index++;
                break;
            case 'J':
                printer.printKeyword("long");
                index++;
                break;
            case 'L', '.':
                boolean typeFlag = caSignature[index] == 'L';
                index++;
                beginIndex = index;
                c = '.';

                // Recherche de ; ou de <
                while (index < length)
                {
                    c = caSignature[index];
                    if (c == ';' || c == '<') {
                        break;
                    }
                    index++;
                }

                String internalClassName =
                    CharArrayUtil.substring(caSignature, beginIndex, index);

                if (typeFlag)
                {
                    String thisClassName = classFile.getThisClassName();

                    if (constructorFlag)
                    {
                        printer.printConstructor(
                            internalClassName,
                            internalClassNameToClassName(
                                loader, referenceMap, classFile, internalClassName),
                            constructorDescriptor,
                            thisClassName);
                    }
                    else
                    {
                        printer.printType(
                            internalClassName,
                            internalClassNameToClassName(
                                loader, referenceMap, classFile, internalClassName),
                                thisClassName);
                    }
                }
                else
                {
                    printer.print(internalClassNameToClassName(
                        loader, referenceMap, classFile, internalClassName));
                }

                if (c == '<') {
                    printer.print('<');
                    index = writeSignature(
                        loader, printer, referenceMap, classFile,
                        caSignature, length, index + 1, false, null, false);

                    while (caSignature[index] != '>') {
                        printer.print(", ");
                        index = writeSignature(
                            loader, printer, referenceMap, classFile,
                            caSignature, length, index, false, null, false);
                    }
                    printer.print('>');

                    // pass '>'
                    index++;
                }

                // pass ';'
                if (caSignature[index] == ';') {
                    index++;
                }
                break;
            case 'S':
                printer.printKeyword("short");
                index++;
                break;
            case 'T':
                index++;
                beginIndex = index;
                index = CharArrayUtil.indexOf(caSignature, ';', beginIndex);
                printer.print(new String(caSignature, beginIndex, index - beginIndex));
                index++;
                break;
            case 'V':
                printer.printKeyword("void");
                index++;
                break;
            case 'Z':
                printer.printKeyword("boolean");
                index++;
                break;
            case '-':
                printer.print("? ");
                printer.printKeyword("super");
                printer.print(' ');
                index = writeSignature(
                    loader, printer, referenceMap, classFile,
                    caSignature, length, index + 1, false, null, false);
                break;
            case '+':
                printer.print("? ");
                printer.printKeyword("extends");
                printer.print(' ');
                index = writeSignature(
                    loader, printer, referenceMap, classFile,
                    caSignature, length, index + 1, false, null, false);
                break;
            case '*':
                printer.print('?');
                index++;
                break;
            case 'X', 'Y':
                printer.printKeyword("int");
                System.err.println("<UNDEFINED>");
                index++;
                break;
            default:
                // DEBUG
                new Throwable("SignatureWriter.writeSignature: invalid signature '" + String.valueOf(caSignature) + "'")
                        .printStackTrace();
                // DEBUG
            }

            if (varargsFlag)
            {
                if (dimensionLength > 0)
                {
                    while (--dimensionLength > 0) {
                        printer.print("[]");
                    }
                    printer.print("...");
                }
            }
            else
            {
                while (dimensionLength-- > 0) {
                    printer.print("[]");
                }
            }

            if (index >= length || caSignature[index] != '.') {
                break;
            }

            printer.print('.');
        } while (true);

        return index;
    }

    public static String internalClassNameToClassName(
            Loader loader, ReferenceMap referenceMap,
            ClassFile classFile, String internalName)
    {
        if (classFile.getThisClassName().equals(internalName))
        {
            // Use exactly the same name as the type declaration. In particular,
            // a nested class decompiled on its own is declared with its '$' name.
            return classFile.getClassName();
        }
        // La classe n'est pas la classe courante ou l'une de ses classes
        // internes
        final String originalName = internalName;
        int index = internalName.lastIndexOf(StringConstants.INTERNAL_PACKAGE_SEPARATOR);
        int lastIndexOfDollar = internalName.lastIndexOf(StringConstants.INTERNAL_INNER_SEPARATOR);

        if (index != -1)
        {
            String internalPackageName = internalName.substring(0, index);

            if (classFile.getInternalPackageName().equals(internalPackageName))
            {
                // Classe appartenant au même package que la classe courante
                String simpleName = internalName.substring(
                    Math.max(index, lastIndexOfDollar) + 1);
                if (referenceMap.isTypeParameterName(TypeNameUtil.localTypeSimpleName(simpleName))) {
                    internalName = internalName.replace(
                        StringConstants.INTERNAL_PACKAGE_SEPARATOR,
                        StringConstants.PACKAGE_SEPARATOR);
                } else if (referenceMap.isPromotedLocalTypeName(simpleName) && classFile.getInnerClassFile(internalName) == null)
                {
                    // A local type written as a member would hide this class
                    internalName = internalName.replace(
                        StringConstants.INTERNAL_PACKAGE_SEPARATOR,
                        StringConstants.PACKAGE_SEPARATOR);
                } else if (classFile.getInnerClassFile(internalName) != null)
                {
                    // Dans le cas d'une classe interne, on retire le nom
                    // de la classe externe, sauf dans l'en-tete de la classe, ou elle n'est pas visible
                    internalName = TYPE_HEADER.get() == classFile
                        ? internalName.substring(simpleNameStart(classFile.getThisClassName()))
                        : internalName.substring(classFile.getThisClassName().length() + 1);
                }
                else
                {
                    // Le nom est celui d'une classe appartenant au package
                    // de la classe courante
                    internalName = internalName.substring(index + 1);
                }
            } else if ("java/lang".equals(internalPackageName))
            {
                // Si c'est une classe du package "java.lang"
                String internalClassName =
                    internalName.substring(index + 1);

                String currentPackageName = classFile.getInternalPackageName();
                String currentPackageNamePlusInternalClassName =
                    (currentPackageName.isEmpty() ? "" : currentPackageName +
                        StringConstants.INTERNAL_PACKAGE_SEPARATOR) +
                    internalClassName + StringConstants.CLASS_FILE_SUFFIX;

                if (referenceMap.isTypeParameterName(internalClassName)
                        || referenceMap.isPermittedSimpleName(internalClassName)
                        || loader.canLoad(currentPackageNamePlusInternalClassName)) {
                    // Une class du package local contient une classe qui
                    // porte le même nom que la classe du package "java.lang".
                    // On conserve le nom du package.
                    internalName = internalName.replace(StringConstants.INTERNAL_PACKAGE_SEPARATOR,
                        StringConstants.PACKAGE_SEPARATOR);
                } else {
                    internalName = internalClassName;
                }
            } else if (referenceMap.contains(internalName))
            {
                // Si le nom interne fait parti de la liste des "import"
                if (lastIndexOfDollar != -1) {
                    String simpleName = internalName.substring(lastIndexOfDollar + 1);
                    if (isShadowedBySupertypeInnerClass(loader, classFile, internalName, simpleName)) {
                        internalName = internalName.replace(
                                StringConstants.INTERNAL_PACKAGE_SEPARATOR,
                                StringConstants.PACKAGE_SEPARATOR);
                    } else {
                        internalName = simpleName;
                    }
                } else {
                    internalName = internalName.substring(index + 1);
                }
            } else if (lastIndexOfDollar != -1) {
                int firstIndexOfDollar = internalName.indexOf(StringConstants.INTERNAL_INNER_SEPARATOR, index);
                if (referenceMap.contains(internalName.substring(0, firstIndexOfDollar))) {
                    // The outer class is imported
                    internalName = internalName.substring(index+1)
                                               .replace(StringConstants.INTERNAL_INNER_SEPARATOR,
                                                        StringConstants.PACKAGE_SEPARATOR);
                } else {
                    internalName = internalName.replace(StringConstants.INTERNAL_PACKAGE_SEPARATOR,
                            StringConstants.PACKAGE_SEPARATOR);
                }
            } else {
                // Sinon, on conserve le nom du package
                internalName = internalName.replace(StringConstants.INTERNAL_PACKAGE_SEPARATOR,
                        StringConstants.PACKAGE_SEPARATOR);
            }
        }

        if (TypeNameUtil.isLocalTypeShadowedByMember(originalName)) {
            int separator = internalName.lastIndexOf(StringConstants.INTERNAL_INNER_SEPARATOR);
            internalName = internalName.substring(0, separator + 1)
                + TypeNameUtil.localTypeSimpleName(originalName, internalName.substring(separator + 1));
        }
        return TypeNameUtil.localTypeQualifiedName(
                internalName.replace(StringConstants.INTERNAL_INNER_SEPARATOR, StringConstants.INNER_SEPARATOR));
    }

    /** @return the index where the simple name of the class starts: 'a/b/Outer$Inner' is 'Inner' */
    private static int simpleNameStart(String internalName)
    {
        return Math.max(
            internalName.lastIndexOf(StringConstants.INTERNAL_PACKAGE_SEPARATOR),
            internalName.lastIndexOf(StringConstants.INTERNAL_INNER_SEPARATOR)) + 1;
    }

    /**
     * Checks whether a nested type imported by simple name (such as {@code Map.Entry})
     * is shadowed by a member type with the same simple name inherited from a supertype
     * of the current class or any enclosing class (such as {@code MultiSet.Entry}).
     */
    private static boolean isShadowedBySupertypeInnerClass(
            Loader loader, ClassFile classFile, String targetInternalName, String simpleName)
    {
        java.util.Set<String> visited = new java.util.HashSet<>();
        for (ClassFile cf = classFile; cf != null; cf = cf.getOuterClass()) {
            if (supertypeHasInnerClass(loader, cf, targetInternalName, simpleName, visited)) {
                return true;
            }
        }
        return false;
    }

    private static boolean supertypeHasInnerClass(
            Loader loader, ClassFile cf, String targetInternalName, String simpleName, java.util.Set<String> visited)
    {
        for (String parent : directSupertypes(cf)) {
            if (!visited.add(parent)) {
                continue;
            }
            if (isShadowingInnerClass(loader, cf, parent, targetInternalName, simpleName)) {
                return true;
            }
            ClassFile parentCf = resolveSupertype(loader, cf, parent);
            if (parentCf != null && supertypeHasInnerClass(loader, parentCf, targetInternalName, simpleName, visited)) {
                return true;
            }
        }
        return false;
    }

    private static java.util.List<String> directSupertypes(ClassFile cf)
    {
        java.util.List<String> parents = new java.util.ArrayList<>();
        if (cf.getSuperClassName() != null && !"java/lang/Object".equals(cf.getSuperClassName())) {
            parents.add(cf.getSuperClassName());
        }
        if (cf.getInterfaces() != null) {
            for (int iface : cf.getInterfaces()) {
                parents.add(cf.getConstantPool().getConstantClassName(iface));
            }
        }
        return parents;
    }

    private static boolean isShadowingInnerClass(
            Loader loader, ClassFile referrer, String parent, String targetInternalName, String simpleName)
    {
        String candidate = parent + StringConstants.INTERNAL_INNER_SEPARATOR + simpleName;
        return !candidate.equals(targetInternalName)
                && loader.canLoad(candidate + StringConstants.CLASS_FILE_SUFFIX)
                && isAccessibleInnerClass(loader, referrer, candidate);
    }

    private static ClassFile resolveSupertype(Loader loader, ClassFile cf, String parent)
    {
        ClassFile parentCf = cf.getSuperClassAndInterfaces().get(parent);
        if (parentCf != null) {
            return parentCf;
        }
        try {
            return jd.core.process.deserializer.ClassFileDeserializer.deserialize(loader, parent);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static boolean isAccessibleInnerClass(Loader loader, ClassFile referrer, String candidateInternalName)
    {
        try {
            ClassFile candidate = jd.core.process.deserializer.ClassFileDeserializer.deserialize(
                    loader, candidateInternalName);
            if (candidate == null) {
                return false;
            }
            int flags = candidate.getAccessFlags();
            if ((flags & (org.apache.bcel.Const.ACC_PUBLIC | org.apache.bcel.Const.ACC_PROTECTED)) != 0) {
                return true;
            }
            return referrer.getInternalPackageName().equals(candidate.getInternalPackageName())
                    && (flags & org.apache.bcel.Const.ACC_PRIVATE) == 0;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    public static String internalClassNameToShortClassName(
            ReferenceMap referenceMap, ClassFile classFile, String internalClassName)
    {
        int index = internalClassName.lastIndexOf(StringConstants.INTERNAL_PACKAGE_SEPARATOR);

        if (index != -1)
        {
            String aPackageName = internalClassName.substring(0, index);

            if (classFile.getInternalPackageName().equals(aPackageName) || referenceMap.contains(internalClassName))
            {
                internalClassName = internalClassName.substring(index + 1);
            } else {
                internalClassName = internalClassName.replace(
                    StringConstants.INTERNAL_PACKAGE_SEPARATOR,
                    StringConstants.PACKAGE_SEPARATOR);
            }
        }

        return internalClassName.replace(
            StringConstants.INTERNAL_INNER_SEPARATOR,
            StringConstants.INNER_SEPARATOR);
    }

    private static boolean isObjectClass(char[] caSignature, int beginIndex, int endIndex)
    {
        int length = StringConstants.INTERNAL_OBJECT_SIGNATURE.length();

        return endIndex-beginIndex == length && StringConstants.INTERNAL_OBJECT_SIGNATURE.equals(
                CharArrayUtil.substring(caSignature, beginIndex, endIndex));
    }

    /** @return the annotations of the parameter, or null if the attribute has no entry for it */
    private static ParameterAnnotationEntry findParameterAnnotations(ParameterAnnotationEntry[] annotations,
            int parameterIndex, int parameterCount, int firstVisibleParameterIndex)
    {
        if (annotations == null) {
            return null;
        }
        // A shorter table starts at the first parameter of the source
        int index = annotations.length < parameterCount ? parameterIndex - firstVisibleParameterIndex : parameterIndex;
        return index >= 0 && index < annotations.length ? annotations[index] : null;
    }
}
