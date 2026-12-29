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

import org.apache.bcel.classfile.InnerClass;
import org.apache.bcel.classfile.InnerClasses;
import org.jd.core.v1.api.loader.Loader;
import org.jd.core.v1.service.deserializer.classfile.ClassFileDeserializer;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.ExceptionUtil;
import org.jd.core.v1.util.StringConstants;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Builds the legacy class model and its hierarchy/inner-class associations. */
public final class ClassFileModelBuilder
{
    private ClassFileModelBuilder() {
    }

    public static ClassFile build(Loader loader, String internalClassPath)
    {
        return build(loader, internalClassPath, false);
    }

    public static ClassFile build(Loader loader, String internalClassPath, boolean skipInnerClasses)
    {
        try {
            org.jd.core.v1.model.classfile.ClassFile source =
                new ClassFileDeserializer().loadClassFile(loader, internalClassPath, skipInnerClasses);
            return source == null ? null : convert(source, loader, skipInnerClasses);
        }
        catch (IOException e) {
            assert ExceptionUtil.printStackTrace(e);
            return null;
        }
    }

    private static ClassFile convert(org.jd.core.v1.model.classfile.ClassFile source,
            Loader loader, boolean skipInnerClasses)
    {
        ClassFile classFile = createModel(source, loader);

        if (classFile.getSuperClassName() != null
                && !StringConstants.JAVA_LANG_OBJECT.equals(source.getInternalTypeName())
                && loader.canLoad(classFile.getSuperClassName())) {
            ClassFile superClass = build(loader, classFile.getSuperClassName(), true);
            classFile.getSuperClassAndInterfaces().put(classFile.getSuperClassName(), superClass);
        }

        for (int interfaceIndex : classFile.getInterfaces()) {
            String interfaceName = classFile.getConstantPool().getConstantClassName(interfaceIndex);
            if (loader.canLoad(interfaceName)) {
                ClassFile interfass = build(loader, interfaceName, true);
                classFile.getSuperClassAndInterfaces().put(interfaceName, interfass);
            }
        }

        if (skipInnerClasses) {
            return classFile;
        }

        InnerClasses aics = classFile.getAttributeInnerClasses();
        if (aics == null) {
            return classFile;
        }

        // The v1 deserializer already resolved the inner-class graph. Retain the
        // legacy model's direct-child policy and original InnerClasses flags.
        String prefix = source.getInternalTypeName() + StringConstants.INTERNAL_INNER_SEPARATOR;
        Map<String, Integer> innerFlags = new HashMap<>();
        for (InnerClass innerClass : aics.getInnerClasses()) {
            String name = classFile.getConstantPool().getConstantClassName(innerClass.getInnerClassIndex());
            innerFlags.put(name, innerClass.getInnerAccessFlags());
        }

        List<ClassFile> innerClassFiles = new ArrayList<>();
        if (source.getInnerClassFiles() != null) {
            for (org.jd.core.v1.model.classfile.ClassFile inner : source.getInnerClassFiles()) {
                String name = inner.getInternalTypeName();
                if (!name.startsWith(prefix) || !innerFlags.containsKey(name)) {
                    continue;
                }
                int separator = name.indexOf(StringConstants.INTERNAL_INNER_SEPARATOR, prefix.length());
                if (separator != -1 && loader.canLoad(name.substring(0, separator) + StringConstants.CLASS_FILE_SUFFIX)) {
                    continue;
                }
                ClassFile innerClassFile = convert(inner, loader, false);
                innerClassFile.setAccessFlags(innerFlags.get(name));
                innerClassFile.setOuterClass(classFile);
                innerClassFiles.add(innerClassFile);
            }
        }
        classFile.setInnerClassFiles(innerClassFiles);
        return classFile;
    }

    private static ClassFile createModel(org.jd.core.v1.model.classfile.ClassFile source, Loader loader)
    {
        ConstantPool constantPool = new ConstantPool(source.getConstantPool());

        int accessFlags = source.getAccessFlags();
        int thisClass = source.getClassNameIndex();
        int superClass = source.getSuperclassNameIndex();

        int[] interfaces = source.getInterfaceIndices();
        Field[] fieldInfos = Stream.of(source.getFields()).map(Field::new).toArray(Field[]::new);
        Method[] methodInfos = Stream.of(source.getMethods()).map(Method::new).toArray(Method[]::new);

        return new ClassFile(
                source.getMinorVersion(),
                source.getMajorVersion(),
                constantPool,
                accessFlags, thisClass, superClass,
                interfaces,
                fieldInfos,
                methodInfos,
                source.getAttributes(),
                loader
        );
    }
}

