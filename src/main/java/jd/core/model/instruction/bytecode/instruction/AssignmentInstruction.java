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
package jd.core.model.instruction.bytecode.instruction;

import jd.core.model.classfile.ClassFile;
import jd.core.model.classfile.LocalVariables;

public class AssignmentInstruction extends BinaryOperatorInstruction
{
    /** The priority of the assignment operators, the loosest of the operators: an assignment needs parentheses as an operand */
    public static final int PRIORITY = 14;

    public AssignmentInstruction(
        int opcode, int offset, int lineNumber, int priority, String operator,
        Instruction value1, Instruction value2)
    {
        super(
            opcode, offset, lineNumber, priority,
            null, operator, value1, value2);
    }

    /** An assignment, whatever its operator, is the loosest of the operators for the expression which contains it */
    @Override
    public int getPriority()
    {
        return PRIORITY;
    }

    /** The priority which the operands are compared with: the one of the operator of the compound assignment (+= is +) */
    public int getOperandPriority()
    {
        return super.getPriority();
    }

    @Override
    public String getReturnedSignature(
            ClassFile classFile, LocalVariables localVariables)
    {
        return this.getValue2().getReturnedSignature(classFile, localVariables);
    }
}
