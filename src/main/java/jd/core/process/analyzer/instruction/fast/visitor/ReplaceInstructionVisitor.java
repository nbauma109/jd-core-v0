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
package jd.core.process.analyzer.instruction.fast.visitor;

import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.bytecode.instruction.LambdaInstruction;

/*
 * utilisé par TernaryOpReconstructor
 */
public class ReplaceInstructionVisitor extends AbstractReplaceInstructionVisitor<Instruction>
{
    private int offset;

    public ReplaceInstructionVisitor(int offset, Instruction newInstruction)
    {
        init(offset, newInstruction);
    }

    public void init(int offset, Instruction newInstruction)
    {
        super.init(newInstruction);
        this.offset = offset;
    }

    @Override
    protected Instruction match(Instruction instruction)
    {
        // (a lambda is at the offset which follows the one of its invokedynamic)
        if (instruction.getOffset() == offset || instruction instanceof LambdaInstruction && instruction.getOffset() == offset + 1) {
            return instruction;
        }
        return null;
    }
}
