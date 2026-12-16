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
package jd.core.model.instruction.fast.instruction;

import org.apache.bcel.classfile.ConstantCP;
import org.apache.bcel.classfile.ConstantClass;
import org.apache.bcel.classfile.ConstantNameAndType;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import jd.core.model.classfile.ConstantPool;
import jd.core.model.classfile.LocalVariable;
import jd.core.model.classfile.LocalVariables;
import jd.core.model.instruction.bytecode.instruction.ALoad;
import jd.core.model.instruction.bytecode.instruction.IfInstruction;
import jd.core.model.instruction.bytecode.instruction.IndexInstruction;
import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.bytecode.instruction.InvokeNoStaticInstruction;
import jd.core.model.instruction.bytecode.instruction.Invokevirtual;
import jd.core.model.instruction.bytecode.instruction.StoreInstruction;

/**
 * try-catch-finally
 */
public class FastTry extends FastList {
    private final List<FastCatch> catches;
    private final List<Instruction> finallyInstructions;
    private final List<Instruction> resources;
    private int removedTryGotoOffset = -1;
    private int removedTryGotoJumpOffset = -1;

    public FastTry(int opcode, int offset, int lineNumber, int branch, List<Instruction> instructions, List<FastCatch> catches, List<Instruction> finallyInstructions) {
        super(opcode, offset, lineNumber, branch, instructions);
        this.catches = catches;
        this.finallyInstructions = finallyInstructions;
        this.resources = new ArrayList<>();
    }

    public List<FastCatch> getCatches() {
        return catches;
    }

    public List<Instruction> getFinallyInstructions() {
        return finallyInstructions;
    }

    public void setRemovedTryGoto(int offset, int jumpOffset) {
        this.removedTryGotoOffset = offset;
        this.removedTryGotoJumpOffset = jumpOffset;
    }

    public boolean hasRemovedTryGoto() {
        return removedTryGotoOffset != -1;
    }

    public int getRemovedTryGotoOffset() {
        return removedTryGotoOffset;
    }

    public int getRemovedTryGotoJumpOffset() {
        return removedTryGotoJumpOffset;
    }

    /** Forgets the removed jump, once the statement is followed by an explicit "break". */
    public void clearRemovedTryGoto() {
        this.removedTryGotoOffset = -1;
        this.removedTryGotoJumpOffset = -1;
    }

    public static class FastCatch {
        int exceptionOffset;
        int exceptionTypeIndex;
        int[] otherExceptionTypeIndexes;
        int localVarIndex;
        List<Instruction> instructions;
        int removedGotoOffset = -1;
        int removedGotoJumpOffset = -1;

        public FastCatch(int exceptionOffset, int exceptionTypeIndex, int[] otherExceptionTypeIndexes, int localVarIndex, List<Instruction> instructions) {
            this.exceptionOffset = exceptionOffset;
            this.exceptionTypeIndex = exceptionTypeIndex;
            this.otherExceptionTypeIndexes = otherExceptionTypeIndexes;
            this.localVarIndex = localVarIndex;
            this.instructions = instructions;
        }

        public boolean removeOutOfBounds(int firstLineNumber) {
            return instructions.removeIf(instr -> instr.getLineNumber() < firstLineNumber);
        }

        public int localVarIndex() {
            return localVarIndex;
        }

        public int exceptionOffset() {
            return exceptionOffset;
        }

        public int exceptionTypeIndex() {
            return exceptionTypeIndex;
        }

        public List<Instruction> instructions() {
            return instructions;
        }

        public boolean hasRemovedGoto() {
            return removedGotoOffset != -1;
        }

        public int getRemovedGotoJumpOffset() {
            return removedGotoJumpOffset;
        }

        public void setRemovedGoto(int offset, int jumpOffset) {
            this.removedGotoOffset = offset;
            this.removedGotoJumpOffset = jumpOffset;
        }

        public int[] otherExceptionTypeIndexes() {
            return otherExceptionTypeIndexes;
        }
    }

    public void removeOutOfBounds() {
        if (getInstructions().isEmpty()) {
            return;
        }
        int firstLineNumber = instructions.get(0).getLineNumber();
        for (Instruction instruction : instructions) {
            if (instruction instanceof FastTry fastTry) {
                fastTry.removeOutOfBounds();
                if (!fastTry.getInstructions().isEmpty()) {
                    fastTry.cleanUpCatches(fastTry.getInstructions().get(0).getLineNumber());
                }
            }
        }
        cleanUpCatches(firstLineNumber);
    }

    private void cleanUpCatches(int firstLineNumber) {
        for (Iterator<FastCatch> iterator = catches.iterator(); iterator.hasNext();) {
            FastCatch fastCatch = iterator.next();
            if (fastCatch.removeOutOfBounds(firstLineNumber) && fastCatch.instructions().isEmpty()) {
                iterator.remove();
            }
        }
    }
    /**
     * The variable which the load reads. The variable of the exception has no entry in the table when its range stops
     * before this use: the nearest one of the slot is then the one.
     */
    static LocalVariable variableOfLoad(LocalVariables localVariables, IndexInstruction load)
    {
        LocalVariable lv = localVariables.getLocalVariableWithIndexAndOffset(load.getIndex(), load.getOffset());
        if (lv == null) {
            lv = localVariables.searchLocalVariableWithIndexAndOffset(load.getIndex(), load.getOffset());
        }
        return lv;
    }


    public boolean removeTryResourcesPattern(LocalVariables localVariables, ConstantPool cp, List<Instruction> instructions) {
        if (instructions == null || instructions.size() < 4) {
            return false;
        }
        for (int i = instructions.size() - 1; i >= 3; i--) {
            Instruction firstInstruction = instructions.get(i-3);
            int firstLineNumber = firstInstruction.getLineNumber();
            if (instructions.subList(i-3, i).stream().anyMatch(instr -> instr.getLineNumber() != firstLineNumber)) {
                continue;
            }
            if (!(firstInstruction instanceof IfInstruction)) {
                continue;
            }
            if (!(instructions.get(i-2) instanceof IfInstruction)) {
                continue;
            }
            if (!(instructions.get(i-1) instanceof FastTry)) {
                continue;
            }
            if (!(instructions.get(i) instanceof InvokeNoStaticInstruction)) {
                continue;
            }
            IfInstruction firstIf = (IfInstruction) firstInstruction;
            IfInstruction secondIf = (IfInstruction) instructions.get(i-2);
            FastTry fastTry = (FastTry) instructions.get(i-1);
            InvokeNoStaticInstruction invokeNoStaticInstruction = (InvokeNoStaticInstruction) instructions.get(i);
            if (!(firstIf.getValue() instanceof ALoad)) {
                continue;
            }
            if (!(invokeNoStaticInstruction.getObjectref() instanceof ALoad)) {
                continue;
            }
            if (((ALoad) firstIf.getValue()).getIndex() != ((ALoad) invokeNoStaticInstruction.getObjectref()).getIndex()) {
                continue;
            }
            if (fastTry.getInstructions() == null || fastTry.getInstructions().size() != 1) {
                continue;
            }
            if (fastTry.getCatches() == null || fastTry.getCatches().size() != 1) {
                continue;
            }
            if (fastTry.getCatches().get(0).instructions() == null || fastTry.getCatches().get(0).instructions().size() != 1) {
                continue;
            }
            if (!(fastTry.getCatches().get(0).instructions().get(0) instanceof Invokevirtual)) {
                continue;
            }
            Invokevirtual catchInstruction = (Invokevirtual) fastTry.getCatches().get(0).instructions().get(0);
            if (!(catchInstruction.getObjectref() instanceof ALoad)) {
                continue;
            }
            ALoad aLoad2 = (ALoad) catchInstruction.getObjectref();
            if (((ALoad) secondIf.getValue()).getIndex() != aLoad2.getIndex()) {
                continue;
            }
            if (!(fastTry.getInstructions().get(0) instanceof InvokeNoStaticInstruction)) {
                continue;
            }
            InvokeNoStaticInstruction tryInstruction = (InvokeNoStaticInstruction) fastTry.getInstructions().get(0);
            if (!(tryInstruction.getObjectref() instanceof ALoad)) {
                continue;
            }
            ALoad aLoad1 = (ALoad) tryInstruction.getObjectref();
            if (((ALoad) firstIf.getValue()).getIndex() != aLoad1.getIndex()) {
                continue;
            }
            LocalVariable lv1 = variableOfLoad(localVariables, aLoad1);
            LocalVariable lv2 = variableOfLoad(localVariables, aLoad2);
            // A lambda is analyzed twice: the variable of the exception, which the first analysis removed, is no more there
            if (lv1 == null) {
                continue;
            }
            lv1.setTryResources(this);
            ConstantCP catchInstructionMethodref = cp.getConstantMethodref(catchInstruction.getIndex());
            ConstantClass catchInstructionClass = cp.getConstantClass(catchInstructionMethodref.getClassIndex());
            ConstantNameAndType catchInstructionMethod = cp.getConstantNameAndType(catchInstructionMethodref.getNameAndTypeIndex());
            String catchInstructionMethodName = cp.getConstantUtf8(catchInstructionMethod.getNameIndex());
            String catchInstructionMethodDesc = cp.getConstantUtf8(catchInstructionMethod.getSignatureIndex());
            String catchInstructionClassName = cp.getConstantUtf8(catchInstructionClass.getNameIndex());
            if (lv2 != null
                && "java/lang/Throwable".equals(catchInstructionClassName)
                && "addSuppressed".equals(catchInstructionMethodName)
                && "(Ljava/lang/Throwable;)V".equals(catchInstructionMethodDesc)) {
                lv2.setThrowableFromTryResources(true);
                if (lv2.isExceptionOrThrowable(cp)) {
                    lv2.setToBeRemoved(true);
                }
            }
            instructions.remove(i);
            instructions.remove(i-1);
            instructions.remove(i-2);
            instructions.remove(i-3);
            return true;
        }
        return false;
    }

    public void addResource(StoreInstruction si, LocalVariable lv) {
        resources.add(new FastDeclaration(si.getOffset(), si.getLineNumber(), lv, si));
        lv.setDeclarationFlag(true);
    }

    public List<Instruction> getResources() {
        return resources;
    }

    public boolean processTryResources() {
        boolean processed = false;
        List<Instruction> instructions = getInstructions();
        if (instructions.size() == 1) {
            Iterator<Instruction> iterator = instructions.iterator();
            Instruction instruction = iterator.next();
            if (instruction instanceof FastTry fastTry && fastTry.isResourceOnly()) {
                iterator.remove();
                resources.addAll(fastTry.getResources());
                instructions.addAll(fastTry.getInstructions());
                processed = true;
            }
        }
        return processed;
    }

    public void removeOutOfBoundsInstructions(int maxLineNumber) {
        if (maxLineNumber <= 0) {
            return;
        }

        // Remove try instructions that are out of bounds and should be found in finally instructions
        instructions.removeIf(tryInstr -> tryInstr.getLineNumber() >= maxLineNumber);
        for (Instruction instruction : instructions) {
            if (instruction instanceof FastTry nestedTry) {
                nestedTry.removeOutOfBoundsInstructions(maxLineNumber);
            }
        }
        // Remove catch instructions that are out of bounds and should be found in finally instructions
        for (FastCatch fastCatch : catches) {
            fastCatch.instructions().removeIf(catchInstr -> catchInstr.getLineNumber() >= maxLineNumber);
        }
    }

    public boolean isResourceOnly() {
        return hasResource() && !hasCatch() && !hasFinally();
    }

    public boolean hasResource() {
        return !resources.isEmpty();
    }

    public boolean hasFinally() {
        return finallyInstructions != null && !finallyInstructions.isEmpty();
    }

    public boolean hasCatch() {
        return catches != null && !catches.isEmpty();
    }
}
