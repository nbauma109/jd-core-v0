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
package jd.core.process.analyzer.instruction.bytecode;

import org.apache.bcel.Const;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import jd.core.model.instruction.bytecode.ByteCodeConstants;
import jd.core.model.instruction.bytecode.instruction.BranchInstruction;
import jd.core.model.instruction.bytecode.instruction.ComplexConditionalBranchInstruction;
import jd.core.model.instruction.bytecode.instruction.ConditionalBranchInstruction;
import jd.core.model.instruction.bytecode.instruction.Goto;
import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.bytecode.instruction.TernaryOperator;
import jd.core.model.instruction.bytecode.instruction.Switch;
import jd.core.process.analyzer.instruction.bytecode.util.ByteCodeUtil;

/**
 * Aggrege les instructions 'if'
 */
public final class ComparisonInstructionAnalyzer
{
    private ComparisonInstructionAnalyzer() {
    }

    /*
     *                            début de liste        fin de liste
     *                            |                                |
     * Liste    ... --|----|---|==0===1===2===3===4===5===6==7=...=n---|--| ...
     */
    public static void aggregate(List<Instruction> list)
    {
        aggregateNestedTernaryConditions(list);
        int afterOffest = -1;
        int index = list.size();

        while (index-- > 0)
        {
            Instruction instruction = list.get(index);

            if (ByteCodeUtil.isIfInstruction(instruction.getOpcode(), false) && index > 0)
            {
                Instruction prevI = list.get(index-1);

                if (ByteCodeUtil.isIfOrGotoInstruction(prevI.getOpcode(), false))
                {
                    BranchInstruction bi     = (BranchInstruction)instruction;
                    BranchInstruction prevBi = (BranchInstruction)prevI;

                    int prevBiJumpOffset = prevBi.getJumpOffset();

                    // Le 2eme if appartient-il au même bloc que le 1er ?
                            if (prevBiJumpOffset == bi.getJumpOffset() ||
                                prevBi.getBranch() > 0 && prevBiJumpOffset <= afterOffest)
                    {
                        // Oui
                        // Test complexe : plusieurs instructions byte-code de test
                        index = analyzeIfInstructions(
                            list, index, bi, afterOffest);
                    }
                }
            }

            afterOffest = instruction.getOffset();
        }
    }

    /**
     * A nested conditional used as a test can have several gotos to the true body, while every leaf
     * tests for the false body. Recover the decision tree before the ordinary backwards aggregation
     * mistakes an inner goto for the end of the outer conditional.
     */
    static void aggregateNestedTernaryConditions(List<Instruction> list)
    {
        int start = 0;
        while (start < list.size()) {
            if (!(list.get(start) instanceof ConditionalBranchInstruction)) {
                start++;
            } else {
                int end = conditionEnd(list, start);
                start = aggregateNestedCondition(list, start, end) ? start + 1 : end;
            }
        }
    }

    private static int conditionEnd(List<Instruction> list, int start)
    {
        int end = start;
        while (end < list.size() && (list.get(end) instanceof ConditionalBranchInstruction || list.get(end) instanceof Goto)) {
            end++;
        }
        return end;
    }

    private static boolean aggregateNestedCondition(List<Instruction> list, int start, int end)
    {
        if (end == list.size() || !(list.get(end - 1) instanceof ConditionalBranchInstruction last)
                || last.getJumpOffset() <= list.get(end).getOffset()) {
            return false;
        }
        List<Goto> gotos = list.subList(start, end).stream().filter(Goto.class::isInstance).map(Goto.class::cast).toList();
        if (gotos.size() < 2) {
            return false;
        }
        int trueTarget = gotos.get(0).getJumpOffset();
        if (trueTarget <= last.getOffset() || trueTarget > list.get(end).getOffset() || hasIncomingBranch(list, start, end)) {
            return false;
        }
        NestedCondition condition = new NestedCondition(list, end, trueTarget, last.getJumpOffset(), new ArrayList<>());
        Instruction expression = condition.parse(start, end, 0);
        if (!(expression instanceof TernaryOperator)) {
            return false;
        }
        condition.invertedTests().forEach(ComparisonInstructionAnalyzer::inverseComparison);
        list.subList(start, end).clear();
        list.add(start, new ComplexConditionalBranchInstruction(ByteCodeConstants.COMPLEXIF,
                last.getOffset(), expression.getLineNumber(), ByteCodeConstants.CMP_NONE,
                new ArrayList<>(List.of(expression)), last.getBranch()));
        return true;
    }

    private static boolean hasIncomingBranch(List<Instruction> list, int start, int end)
    {
        int first = list.get(start).getOffset();
        int last = list.get(end - 1).getOffset();
        for (Instruction instruction : list.subList(0, start)) {
            if (entersCondition(instruction, first, last)) {
                return true;
            }
        }
        for (Instruction instruction : list.subList(end, list.size())) {
            if (entersCondition(instruction, first, last)) {
                return true;
            }
        }
        return false;
    }

    private static boolean entersCondition(Instruction instruction, int first, int last)
    {
        if (instruction instanceof BranchInstruction branch) {
            return entersCondition(branch.getJumpOffset(), first, last);
        }
        if (instruction instanceof Switch sw) {
            return entersCondition(sw.getOffset() + sw.getDefaultOffset(), first, last)
                    || Arrays.stream(sw.getOffsets()).anyMatch(offset -> entersCondition(sw.getOffset() + offset, first, last));
        }
        return false;
    }

    private static boolean entersCondition(int target, int first, int last)
    {
        return target > first && target <= last;
    }

    private record NestedCondition(List<Instruction> list, int outerEnd, int trueTarget, int falseTarget,
            List<Instruction> invertedTests)
    {
        Instruction parse(int start, int end, int depth)
        {
            if (depth >= 64 || !(list.get(start) instanceof ConditionalBranchInstruction test)) {
                return null;
            }
            int target = test.getJumpOffset();
            if (target == falseTarget) {
                return isLeaf(start, end) ? test : null;
            }
            if (target <= test.getOffset()) {
                return null;
            }
            int split = splitAt(start + 1, end, target);
            if (split <= start + 1 || split >= end) {
                return null;
            }
            Instruction left = parse(start + 1, split, depth + 1);
            Instruction right = parse(split, end, depth + 1);
            if (left == null || right == null) {
                return null;
            }
            invertedTests.add(test);
            return new TernaryOperator(ByteCodeConstants.TERNARYOP, right.getOffset(), test.getLineNumber(), test, left, right);
        }

        private int splitAt(int index, int end, int target)
        {
            while (index < end && list.get(index).getOffset() < target) {
                index++;
            }
            return index;
        }

        private boolean isLeaf(int start, int end)
        {
            // Every non-final leaf must explicitly skip the subsequent conditions on its true path.
            return end == start + 2 && list.get(start + 1) instanceof Goto jump && jump.getJumpOffset() == trueTarget
                    || end == outerEnd && end == start + 1;
        }
    }

    /*
     *                            début de liste        fin de liste
     *                            |               index            |
     *                            |                   |            |
     * Liste    ... --|----|---|==0===1===2===3===4===5===6==7=...=n---|--| ...
     *                                            if  if  ?
     *                                            |   |   |
     * Offsets                                    |   |   afterLastBiOffset
     * Instruction                    (if) prevLast   last (if)
     */
    private static int analyzeIfInstructions(
            List<Instruction> list, int index,
            BranchInstruction lastBi, int afterOffest)
    {
        int arrayLength = list.get(list.size()-1).getOffset();
        boolean[] offsetToPreviousGotoFlag = new boolean[arrayLength];
        boolean[] inversedTernaryOpLogic = new boolean[arrayLength];

        // Recherche de l'indexe de la premiere instruction 'if' du bloc et
        // initialisation de 'offsetToPreviousGotoFlag'
        int firstIndex = searchFirstIndex(
            list, index, lastBi, afterOffest,
            offsetToPreviousGotoFlag, inversedTernaryOpLogic);

        firstIndex = reduceFirstIndex(list, firstIndex, index);

        if (firstIndex < index)
        {
            // Extraction des instructions de test formant un bloc
            List<Instruction> branchInstructions =
                new ArrayList<>(index - firstIndex + 1);

            branchInstructions.add(lastBi);
            while (index > firstIndex) {
                branchInstructions.add(list.remove(--index));
            }

            Collections.reverse(branchInstructions);
            list.set(index, createIfInstructions(
                offsetToPreviousGotoFlag, inversedTernaryOpLogic,
                branchInstructions, lastBi));
        }

        return index;
    }

    private static int reduceFirstIndex(
        List<Instruction> list, int firstIndex, int lastIndex)
    {
        int firstOffset = firstIndex == 0 ? 0 : list.get(firstIndex-1).getOffset();
        int newFirstOffset = firstOffset;
        int lastOffset = list.get(lastIndex).getOffset();

        // Reduce 'firstIndex' with previous instructions
        int index = firstIndex;
        while (index-- > 0)
        {
            Instruction i = list.get(index);

            if (ByteCodeUtil.isIfOrGotoInstruction(i.getOpcode(), false))
            {
                int jumpOffset = ((BranchInstruction)i).getJumpOffset();
                if (newFirstOffset < jumpOffset && jumpOffset <= lastOffset) {
                    newFirstOffset = jumpOffset;
                }
            }
        }

        // Reduce 'firstIndex' with next instructions
        index = list.size();
        while (--index > lastIndex)
        {
            Instruction i = list.get(index);

            if (ByteCodeUtil.isIfOrGotoInstruction(i.getOpcode(), false))
            {
                int jumpOffset = ((BranchInstruction)i).getJumpOffset();
                if (newFirstOffset < jumpOffset && jumpOffset <= lastOffset) {
                    newFirstOffset = jumpOffset;
                }
            }
        }

        // Search index associated with 'firstOffset'
        if (newFirstOffset != firstOffset)
        {
            for (index=firstIndex; index<=lastIndex; index++)
            {
                Instruction i = list.get(index);
                if (i.getOffset() > newFirstOffset)
                {
                    firstIndex = index;
                    break;
                }
            }
        }

        return firstIndex;
    }

    private static int searchFirstIndex(
        List<Instruction> list, int lastIndex,
        BranchInstruction lastBi, int afterOffest,
        boolean[] offsetToPreviousGotoFlag,
        boolean[] inversedTernaryOpLogic)
    {
        int index = lastIndex;
        int lastBiJumpOffset = lastBi.getJumpOffset();

        Instruction nextInstruction = lastBi;

        while (index-- > 0)
        {
            Instruction instruction = list.get(index);
            int opcode = instruction.getOpcode();

            if (ByteCodeUtil.isIfInstruction(opcode, false))
            {
                BranchInstruction bi = (BranchInstruction)instruction;
                int jumpOffset = bi.getJumpOffset();

                // L'instruction if courante appartient-elle au même bloc que le 1er ?
                if (jumpOffset == lastBiJumpOffset)
                {
                    if (bi.getBranch() > 0 &&
                        instruction.getLineNumber() != Instruction.UNKNOWN_LINE_NUMBER &&
                        nextInstruction.getLineNumber() != Instruction.UNKNOWN_LINE_NUMBER)
                    {
                        // Est-ce que l'une des instructions suivantes a un
                        // numéro de ligne <= a instruction.lineNumber et <
                        // a nextInstruction.lineNumber
                        int length = list.size();
                        boolean instructionBetweenIf = false;

                        // ATTENTION: Fragment de code ralentissement grandement la decompilation
                        for (int i=lastIndex+1; i<length; i++)
                        {
                            Instruction ins = list.get(i);

                            if (ins.getOpcode() == Const.IINC)
                            {
                                int lineNumber = ins.getLineNumber();

                                if (lineNumber != Instruction.UNKNOWN_LINE_NUMBER &&
                                    instruction.getLineNumber() <= lineNumber &&
                                    lineNumber < nextInstruction.getLineNumber())
                                {
                                    instructionBetweenIf = true;
                                    break;
                                }
                            }
                        }
                        // ATTENTION: Fragment de code ralentissement grandement la decompilation

                        if (instructionBetweenIf)
                        {
                            break; // Non
                        }
                    }
                }
                else if (jumpOffset != lastBiJumpOffset &&
                         (bi.getBranch() <= 0 || jumpOffset > afterOffest))
                {
                    break; // Non
                }
            }
            else if (opcode == Const.GOTO)
            {
                Goto g = (Goto)instruction;
                int jumpOffset = g.getJumpOffset();

                // Ce 'goto' appartient-il au même bloc que le 1er 'if' ?
                if (jumpOffset != lastBiJumpOffset &&
                    (jumpOffset <= nextInstruction.getOffset() ||
                     jumpOffset > afterOffest))
                 {
                    break; // Non
                }

                // Recherche de l'offset de l'instruction avant le 'goto'
                if (index <= 0)
                {
                    break; // Non
                }
                Instruction lastInstructionValue1 = list.get(index-1);
                opcode = lastInstructionValue1.getOpcode();

                if (!ByteCodeUtil.isIfInstruction(opcode, false))
                {
                    break; // Non
                }

                int jumpOffsetValue1 =
                    ((BranchInstruction)lastInstructionValue1).getJumpOffset();

                if (g.getOffset() < jumpOffsetValue1 &&
                    jumpOffsetValue1 <= lastBi.getOffset())
                {
                    break; // Non
                }

                // offset de l'instruction avant le saut du goto
                Instruction lastInstructionValue2 = list.get(lastIndex);

                for (int jumpIndex=lastIndex-1; jumpIndex>index; jumpIndex--)
                {
                    Instruction jumpInstruction = list.get(jumpIndex);
                    if (jumpOffset > jumpInstruction.getOffset())
                    {
                        lastInstructionValue2 = jumpInstruction;
                        break;
                    }
                }

                opcode = lastInstructionValue2.getOpcode();

                if (!ByteCodeUtil.isIfInstruction(opcode, false))
                 {
                    break; // Non
                }

                int jumpOffsetValue2 =
                    ((BranchInstruction)lastInstructionValue2).getJumpOffset();

                if (jumpOffsetValue1 == jumpOffsetValue2)
                {
                    // Oui ! séquence dans le bon sens
                    int nextOffset = nextInstruction.getOffset();
                    for (int j=g.getOffset()+1; j<nextOffset; j++) {
                        offsetToPreviousGotoFlag[j] = true;
                    }
                }
                else if (jumpOffset == jumpOffsetValue2)
                {
                    // Oui ! séquence inversee : les offsets du Goto et du 1er
                    // sous-test sont inversés => il FAUT inverser le 1er test
                    int nextOffset = nextInstruction.getOffset();
                    for (int j=g.getOffset()+1; j<nextOffset; j++) {
                        offsetToPreviousGotoFlag[j] = true;
                    }

                    inversedTernaryOpLogic[g.getOffset()] = true;
                }
                else
                {
                    // Non
                    break;
                }
            }
            else
            {
                break;
            }

            nextInstruction = instruction;
        }

        return index+1;
    }

    /**
     * Joins a condition to the test which follows it and jumps to the same offset: {@code a != null && b(c ? 1 : 2)}
     * has the test of the call after the ternary operator, which stood between the tests when they were aggregated.
     *
     * @param index the index of the condition, which the removal of the test of the ternary operator has put before the
     *              test of the call
     * @return whether the two instructions were joined
     */
    public static boolean aggregateComplexWithFollowingTest(List<Instruction> list, int index)
    {
        if (index < 0 || index + 1 >= list.size()) {
            return false;
        }
        if (list.get(index) instanceof ComplexConditionalBranchInstruction complex
                && ByteCodeUtil.isIfInstruction(list.get(index + 1).getOpcode(), false)
                && complex.getBranch() > 0 && ((BranchInstruction) list.get(index + 1)).getBranch() > 0
                && complex.getJumpOffset() == ((BranchInstruction) list.get(index + 1)).getJumpOffset())
        {
            BranchInstruction next = (BranchInstruction) list.get(index + 1);
            List<Instruction> tests = new ArrayList<>(List.of(complex, next));
            ComplexConditionalBranchInstruction joined = assembleAndCreateIfInstructions(tests, next);
            setOperator(joined, next, false);
            list.set(index, joined);
            list.remove(index + 1);
            return true;
        }
        return false;
    }

    private static ComplexConditionalBranchInstruction createIfInstructions(
        boolean[] offsetToPreviousGotoFlag,
        boolean[] inversedTernaryOpLogic,
        List<Instruction> branchInstructions,
        BranchInstruction lastBi)
    {
        // Reconstruction des operateurs ternaires
        //  -> Elimination des instructions 'Goto'
        reconstructTernaryOperators(
            offsetToPreviousGotoFlag, inversedTernaryOpLogic,
            branchInstructions, lastBi);

        // Creation de l'instruction ComplexBranchList
        ComplexConditionalBranchInstruction cbl =
            assembleAndCreateIfInstructions(branchInstructions, lastBi);

        // Affectation des comparaisons    & des operateurs
        setOperator(cbl, lastBi, false);

        return cbl;
    }

    private static void reconstructTernaryOperators(
            boolean[] offsetToPreviousGotoFlag,
            boolean[] inversedTernaryOpLogic,
            List<Instruction> branchInstructions,
            BranchInstruction lastBi)
    {
        if (branchInstructions.size() <= 1) {
            return;
        }

        // Recherche des instructions 'if' sautant vers des instructions 'goto'
        // en commencant par la derniere instruction
        int index = branchInstructions.size()-1;
        int nextOffest = branchInstructions.get(index).getOffset();

        while (index-- > 0)
        {
            Instruction i = branchInstructions.get(index);

            if (ByteCodeUtil.isIfInstruction(i.getOpcode(), false))
            {
                BranchInstruction lastTernaryOpTestBi = (BranchInstruction)i;
                int lastTernaryOpTestBiJumpOffset =
                    lastTernaryOpTestBi.getJumpOffset();

                if (lastTernaryOpTestBiJumpOffset >= 0 &&
                    lastBi.getOffset() >= lastTernaryOpTestBiJumpOffset &&
                    offsetToPreviousGotoFlag[lastTernaryOpTestBiJumpOffset])
                {
                    // Extraction de la sous liste d'instructions constituant
                    // le test de l'operateur ternaire
                    List<Instruction> ternaryOpTestInstructions =
                        new ArrayList<>();
                    ternaryOpTestInstructions.add(lastTernaryOpTestBi);

                    while (index > 0)
                    {
                        Instruction ternaryOpTestInstruction =
                            branchInstructions.get(--index);

                        int opcode = ternaryOpTestInstruction.getOpcode();

                        if (!ByteCodeUtil.isIfOrGotoInstruction(opcode, false))
                        {
                            index++;
                            break;
                        }

                        BranchInstruction bi =
                            (BranchInstruction)ternaryOpTestInstruction;
                        int branchOffset = bi.getBranch();
                        int jumpOffset = bi.getOffset() + branchOffset;

                        // L'instruction if courante appartient-elle au même bloc que le 1er ?
                        if (jumpOffset != lastTernaryOpTestBiJumpOffset &&
                            (branchOffset <= 0 || jumpOffset > nextOffest))
                        {
                            // Non
                            index++;
                            break;
                        }

                        branchInstructions.remove(index);
                        ternaryOpTestInstructions.add(ternaryOpTestInstruction);
                    }

                    Instruction test;

                    if (ternaryOpTestInstructions.size() > 1)
                    {
                        Collections.reverse(ternaryOpTestInstructions);
                        test = createIfInstructions(
                            offsetToPreviousGotoFlag, inversedTernaryOpLogic,
                            ternaryOpTestInstructions, lastTernaryOpTestBi);
                    }
                    else
                    {
                        test = lastTernaryOpTestBi;
                    }
                    inverseComparison(test);

                    // Extraction de la sous liste d'instructions constituant
                    // la premiere valeur de l'operateur ternaire (instructions
                    // entre le test et l'instruction 'goto')
                    List<Instruction> ternaryOpValue1Instructions =
                        new ArrayList<>();

                    index++;

                    while (index < branchInstructions.size())
                    {
                        Instruction instruction =
                            branchInstructions.get(index);

                        if (instruction.getOffset() >= lastTernaryOpTestBiJumpOffset) {
                            break;
                        }

                        ternaryOpValue1Instructions.add(instruction);
                        branchInstructions.remove(index);
                    }

                    // Remove last 'goto' instruction
                    Goto g = (Goto)ternaryOpValue1Instructions.remove(
                        ternaryOpValue1Instructions.size()-1);

                    BranchInstruction value1;

                    if (ternaryOpValue1Instructions.size() > 1)
                    {
                        BranchInstruction lastTernaryOpValueBi =
                            (BranchInstruction)ternaryOpValue1Instructions.get(
                                ternaryOpValue1Instructions.size()-1);
                        // Creation de l'instruction ComplexBranchList
                        value1 = assembleAndCreateIfInstructions(
                            ternaryOpValue1Instructions, lastTernaryOpValueBi);
                    }
                    else
                    {
                        value1 = (BranchInstruction)ternaryOpValue1Instructions.get(
                            ternaryOpValue1Instructions.size()-1);
                    }

                    int gotoJumpOffset;

                    if (inversedTernaryOpLogic[g.getOffset()])
                    {
                        gotoJumpOffset = value1.getJumpOffset();
                        inverseComparison(value1);
                    }
                    else
                    {
                        gotoJumpOffset = g.getJumpOffset();
                    }

                    // Extraction de la sous liste d'instructions constituant
                    // la seconde valeur de l'operateur ternaire (instructions entre
                    // l'instruction 'goto' et la prochaine instruction 'goto' ou
                    // jusqu'au saut du test)
                    List<Instruction> ternaryOpValue2Instructions =
                        new ArrayList<>();

                    while (index < branchInstructions.size())
                    {
                        Instruction instruction =
                            branchInstructions.get(index);

                        if (instruction.getOpcode() == Const.GOTO ||
                            instruction.getOffset() >= gotoJumpOffset) {
                            break;
                        }

                        ternaryOpValue2Instructions.add(instruction);
                        branchInstructions.remove(index);
                    }

                    BranchInstruction value2;

                    if (ternaryOpValue2Instructions.size() > 1)
                    {
                        BranchInstruction lastTernaryOpValueBi =
                            (BranchInstruction)ternaryOpValue2Instructions.get(
                                ternaryOpValue2Instructions.size()-1);
                        // Creation de l'instruction ComplexBranchList
                        value2 = assembleAndCreateIfInstructions(
                            ternaryOpValue2Instructions, lastTernaryOpValueBi);
                    }
                    else
                    {
                        value2 = (BranchInstruction)ternaryOpValue2Instructions.get(
                            ternaryOpValue2Instructions.size()-1);
                    }

                    index--;

                    // Create ternary operator
                    TernaryOperator to = new TernaryOperator(
                        ByteCodeConstants.TERNARYOP, value2.getOffset(),
                        test.getLineNumber(), test, value1, value2);

                    List<Instruction> instructions =
                        new ArrayList<>(1);
                    instructions.add(to);

                    // Create complex if instruction
                    ComplexConditionalBranchInstruction cbl = new ComplexConditionalBranchInstruction(
                        ByteCodeConstants.COMPLEXIF, value2.getOffset(), test.getLineNumber(),
                        ByteCodeConstants.CMP_NONE, instructions,
                        value2.getBranch());

                    branchInstructions.set(index, cbl);
                }
            }

            nextOffest = i.getOffset();
        }
    }

    private static ComplexConditionalBranchInstruction assembleAndCreateIfInstructions(
            List<Instruction> branchInstructions,
            BranchInstruction lastBi)
    {
        int length = branchInstructions.size();
        int lastBiOffset  = lastBi.getOffset();

        // Search sub test block
        for (int i=0; i<length; ++i)
        {
            BranchInstruction branchInstruction =
                (BranchInstruction)branchInstructions.get(i);
            int jumpOffset = branchInstruction.getJumpOffset();

            if (branchInstruction.getBranch() > 0 && jumpOffset < lastBiOffset)
            {
                // Inner jump
                BranchInstruction subLastBi = lastBi;
                List<Instruction> subBranchInstructions =
                    new ArrayList<>();

                // Extract sub list
                subBranchInstructions.add(branchInstruction);
                i++;

                while (i < length)
                {
                    branchInstruction =
                        (BranchInstruction)branchInstructions.get(i);

                    if (branchInstruction.getOffset() >= jumpOffset) {
                        break;
                    }

                    subBranchInstructions.add(branchInstruction);
                    subLastBi = branchInstruction;
                    branchInstructions.remove(i);
                    --length;
                }

                --i;

                if (subBranchInstructions.size() > 1)
                {
                    // Recursive call
                    branchInstructions.set(i,
                            assembleAndCreateIfInstructions(
                                    subBranchInstructions, subLastBi));
                }
            }
        }

        //
        analyzeLastTestBlock(branchInstructions);

        // First branch instruction line number
        int lineNumber = branchInstructions.get(0).getLineNumber();

        return new ComplexConditionalBranchInstruction(
            ByteCodeConstants.COMPLEXIF, lastBi.getOffset(), lineNumber,
            ByteCodeConstants.CMP_NONE, branchInstructions, lastBi.getBranch());
    }

    private static void analyzeLastTestBlock(
        List<Instruction> branchInstructions)
    {
        if (branchInstructions.size() <= 1) {
            return;
        }
        int firstJumpOffset = ((BranchInstruction)branchInstructions.get(0)).getJumpOffset();
        boolean isForwardJump = firstJumpOffset > branchInstructions.get(0).getOffset();

        int i = 1;
        while (i < branchInstructions.size() - 1)
        {
            BranchInstruction branchInstruction = (BranchInstruction)branchInstructions.get(i);
            if (firstJumpOffset != branchInstruction.getJumpOffset()) {
                i = extractSubJumpBlock(branchInstructions, i, firstJumpOffset, isForwardJump);
            } else {
                i++;
            }
        }
    }

    private static int extractSubJumpBlock(
        List<Instruction> branchInstructions, int startIndex, int firstJumpOffset, boolean isForwardJump)
    {
        BranchInstruction firstSub = (BranchInstruction)branchInstructions.get(startIndex);
        BranchInstruction subLastBi = firstSub;
        List<Instruction> subJumpInstructions = new ArrayList<>(branchInstructions.size());
        boolean splitAtFirstJump = false;
        subJumpInstructions.add(firstSub);

        int idx = startIndex + 1;
        while (idx < branchInstructions.size())
        {
            BranchInstruction next = (BranchInstruction)branchInstructions.get(idx);
            if (isForwardJump && next.getOffset() >= firstJumpOffset) {
                splitAtFirstJump = true;
                break;
            }
            subLastBi = (BranchInstruction)branchInstructions.remove(idx);
            subJumpInstructions.add(subLastBi);
        }

        if (subJumpInstructions.size() == 1 && (!splitAtFirstJump || startIndex != 1)) {
            return startIndex + 1;
        }

        analyzeLastTestBlock(subJumpInstructions);
        int lineNumber = branchInstructions.get(0).getLineNumber();
        ComplexConditionalBranchInstruction subCbl = new ComplexConditionalBranchInstruction(
                ByteCodeConstants.COMPLEXIF, subLastBi.getOffset(),
                lineNumber, ByteCodeConstants.CMP_NONE,
                subJumpInstructions, subLastBi.getBranch());
        branchInstructions.set(startIndex, subCbl);

        if (splitAtFirstJump && startIndex == 1) {
            // Group [branchInstructions[0], subCbl] so the branch at >= firstJumpOffset
            // combines with the entire preceding (A || B) group rather than only B.
            List<Instruction> prefix = new ArrayList<>(2);
            prefix.add(branchInstructions.get(0));
            prefix.add(subCbl);
            branchInstructions.set(0, new ComplexConditionalBranchInstruction(
                    ByteCodeConstants.COMPLEXIF, subLastBi.getOffset(),
                    lineNumber, ByteCodeConstants.CMP_NONE,
                    prefix, subLastBi.getBranch()));
            branchInstructions.remove(1);
            return 1;
        }
        return splitAtFirstJump ? startIndex + 1 : startIndex;
    }

    private static void setOperator(
        ComplexConditionalBranchInstruction cbl,
        BranchInstruction lastBi, boolean inverse)
    {
        List<Instruction> instructions = cbl.getInstructions();
        int lastIndex = instructions.size()-1;
        BranchInstruction firstBi = (BranchInstruction)instructions.get(0);

        if (firstBi.getJumpOffset() == lastBi.getJumpOffset())
        {
            cbl.setCmp(inverse ?
                ByteCodeConstants.CMP_AND : ByteCodeConstants.CMP_OR);

            for (int i=0; i<=lastIndex; ++i) {
                setOperator(instructions.get(i), inverse);
            }
        }
        else
        {
            cbl.setCmp(inverse ?
                ByteCodeConstants.CMP_OR : ByteCodeConstants.CMP_AND);

            // Inverse all comparaisons except last one
            boolean tmpInverse = !inverse;
            int i = 0;

            while (i < lastIndex) {
                setOperator(instructions.get(i++), tmpInverse);
            }

            setOperator(instructions.get(i), inverse);
        }
    }

    private static void setOperator(Instruction instruction, boolean inverse)
    {
        switch (instruction.getOpcode())
        {
        case ByteCodeConstants.TERNARYOP:
            {
                TernaryOperator to = (TernaryOperator)instruction;
                setOperator(to.getValue1(), inverse);
                setOperator(to.getValue2(), inverse);
            }
            break;
        case ByteCodeConstants.COMPLEXIF:
            {
                ComplexConditionalBranchInstruction cbl = (ComplexConditionalBranchInstruction)instruction;
                int length = cbl.getInstructions().size();

                if (length == 1)
                {
                    setOperator(cbl.getInstructions().get(0), inverse);
                }
                else if (length > 1)
                {
                    setOperator(
                        cbl,
                        (BranchInstruction)cbl.getInstructions().get(length-1),
                        inverse);
                }
            }
            break;
        default:
            {
                if (inverse)
                {
                    ConditionalBranchInstruction cbi =
                        (ConditionalBranchInstruction)instruction;
                    cbi.setCmp(ByteCodeConstants.CMP_MAX_INDEX - cbi.getCmp());
                }
            }
            break;
        }
    }

    public static void inverseComparison(Instruction instruction)
    {
        switch (instruction.getOpcode())
        {
        case ByteCodeConstants.IF,
             ByteCodeConstants.IFCMP,
             ByteCodeConstants.IFXNULL:
            ConditionalBranchInstruction cbi =
                (ConditionalBranchInstruction)instruction;
            cbi.setCmp(ByteCodeConstants.CMP_MAX_INDEX - cbi.getCmp());
            break;
        case ByteCodeConstants.COMPLEXIF:
            ComplexConditionalBranchInstruction ccbi =
                (ComplexConditionalBranchInstruction)instruction;
            ccbi.setCmp(ByteCodeConstants.CMP_OR - ccbi.getCmp());
            for (int i=ccbi.getInstructions().size()-1; i>=0; --i) {
                inverseComparison(ccbi.getInstructions().get(i));
            }
            break;
        case ByteCodeConstants.TERNARYOP:
            TernaryOperator to = (TernaryOperator)instruction;
            inverseComparison(to.getValue1());
            inverseComparison(to.getValue2());
            break;
//        default:
//            System.out.println("debug");
        }
    }

    public static int getLastIndex(List<Instruction> list, int firstIndex)
    {
        int length = list.size();
        int index = firstIndex+1;

        // Recherche de la potentielle derniere instruction de saut
        while (index < length)
        {
            Instruction instruction = list.get(index);
            int opcode = instruction.getOpcode();

            if (!ByteCodeUtil.isIfOrGotoInstruction(opcode, false)) {
                break;
            }
            index++;
        }

        if (index-1 == firstIndex) {
            return firstIndex;
        }

        boolean[] dummy = new boolean[list.get(length-1).getOffset()];

        while (--index > firstIndex)
        {
            // Verification que la potentielle derniere instruction de saut a
            // comme premiere instruction l'instruction à l'indexe 'firstIndex'
            // Recherche de l'indexe de la premiere instruction 'if' du bloc et
            // initialisation de 'offsetToPreviousGotoFlag'
            BranchInstruction lastBi = (BranchInstruction)list.get(index);
            int afterOffest = index+1 < length ? list.get(index+1).getOffset() : -1;

            int firstIndexTmp = searchFirstIndex(
                list, index, lastBi, afterOffest, dummy, dummy);

            firstIndexTmp = reduceFirstIndex(list, firstIndexTmp, index);

            if (firstIndex == firstIndexTmp)
            {
                // trouvé
                break;
            }
        }

        return index;
    }
}
