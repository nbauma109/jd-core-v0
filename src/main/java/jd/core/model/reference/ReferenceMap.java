/*******************************************************************************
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
 ******************************************************************************/
package jd.core.model.reference;

import org.jd.core.v1.util.StringConstants;

import jd.core.util.SignatureUtil;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class ReferenceMap
{
    private final Map<String, Reference> references;
    private final Map<String, String> simpleNameToInternalName;
    private final Set<String> javaLangReferences;
    private final Set<String> typeParameterNames;
    private final Set<String> permittedSimpleNames;
    private final Set<String> promotedLocalTypeNames;
    /** Member types sharing their simple name with another one: none of them can be imported. */
    private final Set<String> clashingTypes;

    public ReferenceMap()
    {
        this.references = new HashMap<>();
        this.simpleNameToInternalName = new HashMap<>();
        this.javaLangReferences = new HashSet<>();
        this.typeParameterNames = new HashSet<>();
        this.permittedSimpleNames = new HashSet<>();
        this.promotedLocalTypeNames = new HashSet<>();
        this.clashingTypes = new HashSet<>();
    }

    public void addJavaLangReference(String internalName) {
        this.javaLangReferences.add(internalName);
    }

    public Set<String> getJavaLangReferences() {
        return this.javaLangReferences;
    }

    public void addTypeParameterNames(Set<String> names) {
        this.typeParameterNames.addAll(names);
    }

    public boolean isTypeParameterName(String name) {
        return this.typeParameterNames.contains(name);
    }

    public void addPromotedLocalTypeNames(Set<String> names) {
        this.promotedLocalTypeNames.addAll(names);
    }

    public boolean isPromotedLocalTypeName(String name) {
        return this.promotedLocalTypeNames.contains(name);
    }

    public void addPermittedSimpleNames(Set<String> names) {
        this.permittedSimpleNames.addAll(names);
    }

    public boolean isPermittedSimpleName(String name) {
        return this.permittedSimpleNames.contains(name);
    }

    public void addClassReference(String internalName)
    {
        if (internalName.charAt(0) == '[')
        {
            String element = SignatureUtil.cutArrayDimensionPrefix(internalName);
            if (element.charAt(0) == 'L') {
                add(SignatureUtil.getInnerName(element));
            }
        }
        else
        {
            add(internalName);
        }
    }

    public void add(String internalName)
    {
        if (internalName.indexOf(';') != -1)
        {
            System.err.println(
                "ReferenceMap.add: InvalidParameterException(" +
                internalName + ")");
            // throw new IllegalArgumentException(internalName);
        }
        else
        {
            if (this.clashingTypes.contains(internalName)) {
                return;
            }

            Reference ref = this.references.get(internalName);

            if (ref == null) {
                String simpleName = internalName.substring(1 + Math.max(
                    internalName.lastIndexOf(StringConstants.INTERNAL_PACKAGE_SEPARATOR),
                    internalName.lastIndexOf(StringConstants.INTERNAL_INNER_SEPARATOR)));
                String other = this.simpleNameToInternalName.putIfAbsent(simpleName, internalName);
                if (other == null || other.equals(internalName)) {
                    this.references.put(internalName, new Reference(internalName));
                } else {
                    // 'a.Type' and 'b.Type': the simple name cannot be imported twice, so none of them is imported
                    this.references.remove(other);
                    this.clashingTypes.add(other);
                    this.clashingTypes.add(internalName);
                }
            } else {
                ref.incCounter();
            }
        }
    }

    public Reference remove(String internalName)
    {
        return this.references.remove(internalName);
    }

    public Collection<Reference> values()
    {
        return this.references.values();
    }

//    public String toString()
//    {
//        return this.references.values().toString();
//    }

    public boolean contains(String internalName)
    {
        return this.references.containsKey(internalName);
    }
}
