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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.bytecode.instruction.StoreInstruction;

public class LocalVariables
{
    private final List<LocalVariable> listOfLocalVariables;
    private boolean hasGenericSignatures;

    private int indexOfFirstLocalVariable;

    public LocalVariables()
    {
        this.listOfLocalVariables = new ArrayList<>(1);
    }

    public LocalVariables(LocalVariable lv)
    {
        this.listOfLocalVariables = Collections.singletonList(lv);
    }

    public LocalVariables(
        LocalVariable[] localVariableTable,
        LocalVariable[] localVariableTypeTable)
    {
        int length = localVariableTable.length;
        this.hasGenericSignatures = localVariableTypeTable != null && localVariableTypeTable.length > 0;

        this.listOfLocalVariables = new ArrayList<>(length);

        for (LocalVariable localVariable : localVariableTable)
        {
            // Search local variable in 'localVariableTypeTable'
            if (localVariableTypeTable != null)
            {
                int typeLength = localVariableTypeTable.length;

                for (int j=0; j<typeLength; j++)
                {
                    LocalVariable typeLocalVariable = localVariableTypeTable[j];

                    if (typeLocalVariable != null &&
                        localVariable.compareTo(typeLocalVariable) == 0)
                    {
                        localVariableTypeTable[j] = null;
                        localVariable = typeLocalVariable;
                        break;
                    }
                }
            }

            add(localVariable);
        }
    }

    public boolean hasGenericSignatures()
    {
        return this.hasGenericSignatures;
    }

    public void add(LocalVariable localVariable)
    {
        final int length = this.listOfLocalVariables.size();
        final int index = localVariable.getIndex();

        for (int i = 0; i < length; ++i)
        {
            LocalVariable lv = this.listOfLocalVariables.get(i);

            if (
                lv.getIndex() == index && lv.getStartPc() > localVariable.getStartPc() ||
                lv.getIndex() > index
                )
            {
                this.listOfLocalVariables.add(i, localVariable);
                return;
            }
        }

        this.listOfLocalVariables.add(localVariable);
    }

    @Override
    public String toString()
    {
        return this.listOfLocalVariables.toString();
    }

    public LocalVariable getLocalVariableAt(int i)
    {
        return i >= this.listOfLocalVariables.size() ? null
                : this.listOfLocalVariables.get(i);
    }

    public LocalVariable getLocalVariableWithIndexAndOffset(int index,
            int offset)
    {
        int length = this.listOfLocalVariables.size();

        for (int i = length - 1; i >= 0; --i) {
            LocalVariable lv = this.listOfLocalVariables.get(i);

            if (lv.getIndex() == index && lv.getStartPc() <= offset
                    && offset < lv.getStartPc() + lv.getLength()) {
                return lv;
            }
        }

        return null;
    }

    public LocalVariable getLocalVariableForStoreInstruction(Instruction instruction)
    {
        if (instruction instanceof StoreInstruction si) {
            return getLocalVariableWithIndexAndOffset(si.getIndex(), si.getOffset());
        }
        return null;
    }

    public boolean containsLocalVariableWithNameIndex(int nameIndex)
    {
        int length = this.listOfLocalVariables.size();

        for (int i = length - 1; i >= 0; --i) {
            LocalVariable lv = this.listOfLocalVariables.get(i);

            if (lv.getNameIndex() == nameIndex) {
                return true;
            }
        }

        return false;
    }

    /**
     * Removes a variable the compiler has made. Without debug information on a slot, a single variable may cover a
     * synthetic variable and an earlier variable using the same slot: that variable must be kept.
     */
    public void removeSyntheticLocalVariable(int index, int offset, int definitionOffset)
    {
        LocalVariable lv = getLocalVariableWithIndexAndOffset(index, offset);
        if (lv != null && lv.getStartPc() >= definitionOffset) {
            removeLocalVariableWithIndexAndOffset(index, offset);
        }
    }

    /**
     * Removes the variable the compiler has made to copy a value. Without debug information on a slot, its variable may
     * also cover a later one using the same slot: that part is kept, with the type of the later variable.
     */
    public void removeCopyLocalVariable(ClassFile classFile, StoreInstruction copy, StoreInstruction reuse)
    {
        LocalVariable lv = getLocalVariableWithIndexAndOffset(copy.getIndex(), copy.getOffset());
        if (reuse == null || lv.getStartPc() < copy.getOffset()
                || reuse.getOffset() >= lv.getStartPc() + lv.getLength()) {
            removeSyntheticLocalVariable(copy.getIndex(), copy.getOffset(), copy.getOffset());
            return;
        }
        lv.startAt(reuse.getOffset());
        String signature = reuse.getReturnedSignature(classFile, this);
        if (signature != null) {
            lv.setSignatureIndex(classFile.getConstantPool().addConstantUtf8(signature));
        }
    }

    public void removeLocalVariableWithIndexAndOffset(int index, int offset)
    {
        int length = this.listOfLocalVariables.size();

        for (int i = length - 1; i >= 0; --i) {
            LocalVariable lv = this.listOfLocalVariables.get(i);

            if (lv.getIndex() == index && lv.getStartPc() <= offset
                    && offset < lv.getStartPc() + lv.getLength())
            {
                this.listOfLocalVariables.remove(i);
                break;
            }
        }
    }

    public LocalVariable searchLocalVariableWithIndexAndOffset(int index,
            int offset)
    {
        int length = this.listOfLocalVariables.size();

        for (int i = length - 1; i >= 0; --i)
        {
            LocalVariable lv = this.listOfLocalVariables.get(i);

            if (lv.getIndex() == index && lv.getStartPc() <= offset) {
                return lv;
            }
        }

        return null;
    }

    public void removeUselessLocalVariables()
    {
        for (int i = this.listOfLocalVariables.size() - 1; i >= 0; i--) {
            LocalVariable lv = this.listOfLocalVariables.get(i);
            if (lv.isToBeRemoved()) {
                this.listOfLocalVariables.remove(i);
            }
        }
    }

    public int size()
    {
        return this.listOfLocalVariables.size();
    }

    public int getIndexOfFirstLocalVariable()
    {
        return indexOfFirstLocalVariable;
    }

    public void setIndexOfFirstLocalVariable(int indexOfFirstLocalVariable)
    {
        this.indexOfFirstLocalVariable = indexOfFirstLocalVariable;
    }

    public List<String> getFormalParameterNames(ConstantPool constantPool) {
        return this.listOfLocalVariables.stream().filter(lv -> lv.getStartPc() == 0).map(constantPool::getLocalVariableName).toList();
    }
}
