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

import org.jd.core.v1.model.javasyntax.type.Type;

import java.util.List;

import jd.core.model.classfile.ClassFile;
import jd.core.model.classfile.LocalVariables;
import jd.core.model.classfile.Method;

public class LambdaInstruction extends Instruction {

    private List<String> parameterNames;
    private final Type returnType;
    private final Method method;
    private final ClassFile classFile;
    private List<Instruction> capturedArguments = java.util.Collections.emptyList();

    public LambdaInstruction(int opcode, int offset, int lineNumber, List<String> parameterNames, Type returnType,  Method method, ClassFile classFile) {
        super(opcode, offset, lineNumber);
        this.parameterNames = parameterNames;
        this.returnType = returnType;
        this.method = method;
        this.classFile = classFile;
    }

    @Override
    public String getReturnedSignature(ClassFile classFile, LocalVariables localVariables) {
        return returnType.getDescriptor();
    }

    public List<Instruction> getInstructions() {
        return method.getFastNodes();
    }

    /** The values of the enclosing method that the lambda captures. */
    public List<Instruction> getCapturedArguments() {
        return capturedArguments;
    }

    public void setCapturedArguments(List<Instruction> capturedArguments) {
        this.capturedArguments = capturedArguments == null ? java.util.Collections.emptyList() : capturedArguments;
    }

    public Method getMethod() {
        return method;
    }

    public ClassFile getClassFile() {
        return classFile;
    }

    public List<String> getParameterNames() {
        return parameterNames;
    }

    public void renameParameter(String name, String newName) {
        parameterNames = parameterNames.stream().map(other -> other.equals(name) ? newName : other).toList();
    }
}
