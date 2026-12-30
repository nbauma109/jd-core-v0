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
package jd.core.model.instruction.bytecode.instruction;

import java.util.ArrayList;
import java.util.List;

import jd.core.model.classfile.ClassFile;
import jd.core.model.classfile.LocalVariables;

public class MethodReference extends Instruction {

    private final List<Instruction> parameters;
    private final String internalTypeName;
    private final String name;
    private final String descriptor;

    public MethodReference(int opcode, int offset, int lineNumber, List<Instruction> parameters, String internalTypeName, String name, String descriptor) {
        super(opcode, offset, lineNumber);
        // (the visitors which replace instructions, such as 'this.this$0' by 'Outer.this', change the receiver in place)
        this.parameters = parameters == null ? null : new ArrayList<>(parameters);
        this.internalTypeName = internalTypeName;
        this.name = name;
        this.descriptor = descriptor;
    }

    @Override
    public String getReturnedSignature(ClassFile classFile, LocalVariables localVariables) {
        return descriptor;
    }

    public String getInternalTypeName() {
        return internalTypeName;
    }

    public String getName() {
        return name;
    }

    public String getDescriptor() {
        return descriptor;
    }

    public List<Instruction> getParameters() {
        return parameters;
    }
}
