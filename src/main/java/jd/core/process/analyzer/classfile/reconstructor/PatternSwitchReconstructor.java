/*******************************************************************************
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
package jd.core.process.analyzer.classfile.reconstructor;

import java.io.IOException;
import org.apache.bcel.classfile.ConstantClass;
import org.apache.bcel.classfile.JavaClass;
import org.apache.bcel.classfile.PermittedSubclasses;
import org.jd.core.v1.api.loader.Loader;
import org.jd.core.v1.service.deserializer.classfile.ClassFileReader;
import org.jd.core.v1.util.StringConstants;
import java.util.HashSet;
import java.util.Set;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import jd.core.model.classfile.ClassFile;
import jd.core.model.classfile.ConstantPool;
import jd.core.model.classfile.LocalVariable;
import jd.core.model.classfile.LocalVariables;
import jd.core.model.classfile.Method;
import jd.core.model.instruction.bytecode.instruction.ALoad;
import jd.core.model.instruction.bytecode.instruction.AConstNull;
import jd.core.model.instruction.bytecode.instruction.AThrow;
import jd.core.model.instruction.bytecode.instruction.ConditionalBranchInstruction;
import jd.core.model.instruction.bytecode.instruction.Goto;
import jd.core.model.instruction.bytecode.instruction.IfInstruction;
import jd.core.model.instruction.bytecode.instruction.InstanceOf;
import jd.core.model.instruction.bytecode.instruction.InvokeNoStaticInstruction;
import jd.core.model.instruction.bytecode.ByteCodeConstants;
import jd.core.model.instruction.bytecode.instruction.InvokeNew;
import jd.core.model.instruction.bytecode.instruction.LookupSwitch;
import jd.core.model.instruction.bytecode.instruction.Switch;
import jd.core.model.instruction.bytecode.instruction.TableSwitch;
import jd.core.model.instruction.bytecode.instruction.CheckCast;
import jd.core.model.instruction.bytecode.instruction.IConst;
import jd.core.model.instruction.bytecode.instruction.IndexInstruction;
import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.bytecode.instruction.Invokestatic;
import jd.core.model.instruction.bytecode.instruction.LoadInstruction;
import jd.core.model.instruction.bytecode.instruction.PatternSwitchSelector;
import jd.core.model.instruction.bytecode.instruction.Pop;
import jd.core.model.instruction.bytecode.instruction.StoreInstruction;
import jd.core.model.instruction.bytecode.instruction.attribute.ValuerefAttribute;
import jd.core.model.instruction.fast.FastConstants;
import jd.core.model.instruction.fast.instruction.FastDeclaration;
import jd.core.model.instruction.fast.instruction.FastLabel;
import jd.core.model.instruction.fast.instruction.FastList;
import jd.core.model.instruction.fast.instruction.FastSwitch;
import jd.core.model.instruction.fast.instruction.FastTest2Lists;
import jd.core.model.instruction.fast.instruction.FastTry;
import jd.core.model.instruction.fast.instruction.FastTry.FastCatch;
import jd.core.process.analyzer.classfile.visitor.SearchInstructionByTypeVisitor;
import jd.core.process.analyzer.instruction.bytecode.ComparisonInstructionAnalyzer;
import jd.core.process.analyzer.instruction.fast.visitor.CheckLocalVariableUsedVisitor;

/**
 * Reconstructs the switches on patterns compiled by javac 21 and later. The test of the
 * switch is the index of the first matching label, computed by the {@code typeSwitch}
 * bootstrap method; each case binds its pattern variable with a cast of the selector.
 */
// Linear matching of a fixed bytecode shape
@SuppressWarnings({"java:S3776", "java:S127", "java:S135"})
public final class PatternSwitchReconstructor {

    private PatternSwitchReconstructor() {
    }

    /**
     * Before the structure of the method is rebuilt: the guards and the nested patterns of a case
     * jump to a block restarting the matching at the next label, which is turned into the
     * 'when' clause and the record components of the case.
     */
    public static void reconstructCases(ClassFile classFile, Method method, List<Instruction> list) {
        LocalVariables localVariables = method.getLocalVariables();
        if (localVariables == null) {
            return;
        }
        for (int s = 0; s < list.size(); s++) {
            if (list.get(s) instanceof Switch lookup && lookup.getKey() instanceof PatternSwitchSelector selector) {
                removeRestarts(list, lookup, selector);
                reconstructRecordCases(classFile, method, list, lookup, selector);
                for (Instruction typeTest : selector.getTypeTests()) {
                    if (list.contains(typeTest)) {
                        // The test belongs to a pattern that could not be rebuilt
                        throw new IllegalStateException("Type test of a nested pattern");
                    }
                }
                if (!selector.getRecordComponents().isEmpty()) {
                    if (containsPatternSwitchInside(list, lookup)) {
                        // The compiler merges the cases starting with the same record pattern into a nested switch
                        throw new IllegalStateException("Nested patterns of a pattern switch");
                    }
                    PatternMatchingReconstructor.removeMatchExceptionHandlers(classFile, method, list);
                }
            }
        }
    }

    private static boolean containsPatternSwitchInside(List<Instruction> list, Switch outer) {
        int end = outer.getOffset();
        for (int offset : outer.getOffsets()) {
            end = Math.max(end, outer.getOffset() + offset);
        }
        for (Instruction instruction : list) {
            if (instruction != outer && instruction instanceof Switch inner && inner.getKey() instanceof PatternSwitchSelector
                    && inner.getOffset() > outer.getOffset() && inner.getOffset() <= end + 1) {
                return true;
            }
        }
        return false;
    }

    private static void removeRestarts(List<Instruction> list, Switch lookup, PatternSwitchSelector selector) {
        int restartVariable = selector.getRestartIndexVariable();
        for (int r = list.size() - 2; r > 0; r--) {
            if (!(list.get(r) instanceof StoreInstruction store) || store.getIndex() != restartVariable
                    || !(store.getValueref() instanceof IConst)
                    || !(list.get(r + 1) instanceof Goto jump) || jump.getJumpOffset() != selector.getOffset()
                    || store.getOffset() < lookup.getOffset()) {
                continue;
            }
            int blockStart = list.get(r - 1).getOffset();
            int blockEnd = jump.getOffset();
            selector.getBodyOffsets().merge(keyOfCase(lookup, store.getOffset()), blockEnd + 3, Math::max);
            // Conditions failing the case jump to the restart block
            for (int i = r - 1; i >= 0; i--) {
                Instruction candidate = list.get(i);
                if (candidate instanceof ConditionalBranchInstruction branch && branch.getJumpOffset() > blockStart
                        && branch.getJumpOffset() <= store.getOffset()) {
                    if (isComponentTypeTest(list, i)) {
                        // The test of a nested pattern, read with the components of the record
                        selector.getTypeTests().add(candidate);
                        continue;
                    }
                    if (!isConstantTest(candidate)) {
                        ComparisonInstructionAnalyzer.inverseComparison(candidate);
                        addGuard(selector, keyOfCase(lookup, candidate.getOffset()), candidate);
                    }
                    list.remove(i);
                    r--;
                }
            }
            // A condition jumping over the restart block is the 'when' clause of the case
            if (r > 0 && list.get(r - 1) instanceof ConditionalBranchInstruction guard
                    && guard.getJumpOffset() > blockEnd && !isConstantTest(guard)) {
                addGuard(selector, keyOfCase(lookup, guard.getOffset()), guard);
                list.remove(r - 1);
                r--;
            }
            // A jump over the restart block
            if (list.get(r - 1) instanceof Goto over && over.getJumpOffset() > blockEnd) {
                list.remove(r - 1);
                r--;
            }
            list.subList(r, r + 2).clear();
        }
    }

    /** A test of the type of the component just read from a record: the type pattern of that component. */
    private static boolean isComponentTypeTest(List<Instruction> list, int index) {
        return index > 0 && list.get(index) instanceof IfInstruction test && test.getCmp() == ByteCodeConstants.CMP_EQ
                && test.getValue() instanceof InstanceOf instanceOf && instanceOf.getObjectref() instanceof ALoad tested
                && list.get(index - 1) instanceof StoreInstruction read && read.getIndex() == tested.getIndex()
                && read.getValueref() instanceof InvokeNoStaticInstruction accessor && accessor.getArgs().isEmpty();
    }

    private static int keyAt(Switch sw, int index) {
        return sw instanceof LookupSwitch lookup ? lookup.getKey(index) : ((TableSwitch) sw).getLow() + index;
    }

    private static void addGuard(PatternSwitchSelector selector, int key, Instruction guard) {
        if (selector.getGuards().putIfAbsent(key, guard) != null) {
            // A guard made of several conditions would lose some of them: leave the method as byte code
            throw new IllegalStateException("Composite guard of a pattern switch");
        }
    }

    private static boolean isConstantTest(Instruction instruction) {
        return instruction instanceof IfInstruction test && test.getValue() instanceof IConst;
    }

    /** Key of the case whose code contains the given offset. */
    private static int keyOfCase(Switch lookup, int offset) {
        int bestKey = -1;
        int bestStart = -1;
        for (int i = 0; i < lookup.getOffsets().length; i++) {
            int start = lookup.getOffset() + lookup.getOffset(i);
            if (start <= offset && start > bestStart) {
                bestStart = start;
                bestKey = keyAt(lookup, i);
            }
        }
        return bestKey;
    }

    /** Offset where the case following the one starting at the given offset begins. */
    private static int nextCaseOffset(Switch lookup, int caseStart) {
        int next = Integer.MAX_VALUE;
        for (int offset : lookup.getOffsets()) {
            int start = lookup.getOffset() + offset;
            if (start > caseStart && start < next) {
                next = start;
            }
        }
        return next;
    }

    private static boolean guardReads(PatternSwitchSelector selector, int key, int variableIndex) {
        Instruction guard = selector.getGuards().get(key);
        return guard != null && jd.core.process.analyzer.instruction.fast.visitor.CheckLocalVariableUsedVisitor.visit(
            used -> used instanceof jd.core.model.instruction.bytecode.instruction.LoadInstruction
                    && used.getIndex() == variableIndex, guard);
    }

    private static void reconstructRecordCases(ClassFile classFile, Method method, List<Instruction> list,
            Switch lookup, PatternSwitchSelector selector) {
        for (int i = 0; i < lookup.getOffsets().length; i++) {
            int caseStart = lookup.getOffset() + lookup.getOffset(i);
            int first = 0;
            while (first < list.size() && list.get(first).getOffset() < caseStart) {
                first++;
            }
            if (first + 1 >= list.size() || !(list.get(first) instanceof StoreInstruction recordStore)
                    || !(recordStore.getValueref() instanceof CheckCast cast) || !(cast.getObjectref() instanceof ALoad source)
                    || source.getIndex() != selector.getIndex()) {
                continue;
            }
            if (guardReads(selector, keyAt(lookup, i), recordStore.getIndex())) {
                // The guard still uses the record variable: it cannot be replaced by a record pattern
                continue;
            }
            List<LocalVariable> components = new ArrayList<>();
            int end = PatternMatchingReconstructor.collectComponents(classFile, method, list, first + 1,
                    recordStore.getIndex(), classFile.getConstantPool().getConstantClassName(cast.getIndex()), components);
            if (end < 0 || PatternMatchingReconstructor.isUsedAfter(list, end, recordStore.getIndex(), nextCaseOffset(lookup, caseStart), method.getCodeExceptions())
                    || PatternMatchingReconstructor.areTemporariesUsedAfter(list, end, method, nextCaseOffset(lookup, caseStart))) {
                continue;
            }
            list.subList(first, end).clear();
            PatternMatchingReconstructor.markBindings(classFile, method, components);
            selector.getRecordComponents().put(keyAt(lookup, i), components);
        }
    }

    public static void reconstruct(ClassFile classFile, Method method, List<Instruction> fastList) {
        LocalVariables localVariables = method.getLocalVariables();
        if (localVariables == null) {
            return;
        }
        FastSwitch fs;
        while ((fs = findUnprocessed(fastList)) != null) {
            process(classFile, method, localVariables, fastList, fs, (PatternSwitchSelector) fs.getTest());
        }
    }

    private static FastSwitch findUnprocessed(List<Instruction> fastList) {
        SearchInstructionByTypeVisitor<FastSwitch> visitor = new SearchInstructionByTypeVisitor<>(FastSwitch.class,
                fs -> fs.getPatternSelector() == null && fs.getTest() instanceof PatternSwitchSelector);
        for (Instruction instruction : fastList) {
            FastSwitch fs = visitor.visit(instruction);
            if (fs != null) {
                return fs;
            }
        }
        return null;
    }

    private static void process(ClassFile classFile, Method method, LocalVariables localVariables, List<Instruction> fastList,
            FastSwitch fs, PatternSwitchSelector selector) {
        fs.setPatternSelector(selector);
        boolean exhaustive = removeMatchExceptionDefault(classFile, localVariables, fs, selector);
        moveTrailingCode(fastList, fs);
        boolean total = labelTotalPattern(classFile, fs, selector);
        for (FastSwitch.Pair pair : fs.getPairs()) {
            List<Instruction> instructions = pair.getInstructions();
            if (pair.isDefault() || instructions == null || instructions.isEmpty()) {
                continue;
            }
            LocalVariable binding = bindingOf(localVariables, instructions.get(0), selector);
            if (binding != null) {
                instructions.remove(0);
                PatternMatchingReconstructor.markBinding(classFile, method, binding);
                selector.getBindings().put(pair.getKey(), binding);
            }
        }
        // Declarations of the bound variables are part of the patterns
        removeIf(fastList, instruction -> instruction instanceof FastDeclaration declaration
                && declaration.getInstruction() == null && declaration.getLv().isPatternBinding());
        // The variable holding the index to restart from is only needed by guards
        removeRestartInitialization(fastList, fs, selector.getRestartIndexVariable());
        foldSelectorVariable(classFile, fastList, fs, selector);
        if (!exhaustive && !total && isStatement(fastList, fs)) {
            addEmptyDefault(fs);
        }
    }

    /** Only the initialization of the synthetic variable, just before the switch, is removed. */
    private static void removeRestartInitialization(List<Instruction> fastList, FastSwitch fs, int restartVariable) {
        forEachList(fastList, list -> {
            int switchIndex = indexOfStatementContaining(list, fs);
            if (switchIndex < 0 || !isDirectUse(list.get(switchIndex), fs)) {
                return;
            }
            for (int i = Math.max(0, switchIndex - 2); i < switchIndex; i++) {
                if (isConstantStore(list.get(i), restartVariable)) {
                    list.remove(i);
                    return;
                }
            }
        });
    }

    /** The case with a pattern matching everything left is the default of the switch: it gets its label back. */
    private static boolean labelTotalPattern(ClassFile classFile, FastSwitch fs, PatternSwitchSelector selector) {
        FastSwitch.Pair[] pairs = fs.getPairs();
        boolean labeled = false;
        for (int i = 0; i < pairs.length; i++) {
            List<Instruction> instructions = pairs[i].getInstructions();
            if (!pairs[i].isDefault() || instructions == null || instructions.isEmpty()) {
                continue;
            }
            Instruction first = instructions.get(0) instanceof FastDeclaration declaration
                    ? declaration.getInstruction() : instructions.get(0);
            if (first instanceof StoreInstruction store && store.getValueref() instanceof CheckCast cast
                    && cast.getObjectref() instanceof ALoad load && load.getIndex() == selector.getIndex()) {
                FastSwitch.Pair relabeled = new FastSwitch.Pair(false, selector.addLabel(cast.getIndex()), pairs[i].getOffset());
                selector.getReferencedTypes().add(classFile.getConstantPool().getConstantClassName(cast.getIndex()));
                relabeled.setInstructions(instructions);
                pairs[i] = relabeled;
                labeled = true;
            }
        }
        return labeled;
    }

    /**
     * Without a 'break', the code of the last case is not delimited: it follows the switch in the
     * enclosing list, where nothing else can reach it.
     */
    private static void moveTrailingCode(List<Instruction> fastList, FastSwitch fs) {
        FastSwitch.Pair[] pairs = fs.getPairs();
        FastSwitch.Pair last = pairs.length == 0 ? null : pairs[pairs.length - 1];
        if (last == null || last.getInstructions() != null || hasBreak(pairs)) {
            return;
        }
        forEachList(fastList, list -> {
            int index = list.indexOf(fs);
            if (index >= 0 && last.getInstructions() == null) {
                List<Instruction> trailing = list.subList(index + 1, list.size());
                last.setInstructions(new ArrayList<>(trailing));
                trailing.clear();
            }
        });
    }

    /** A case leaving the switch shares the code after it with the last case: it does not belong to the last one. */
    private static boolean hasBreak(FastSwitch.Pair[] pairs) {
        for (FastSwitch.Pair pair : pairs) {
            if (pair.getInstructions() != null) {
                for (Instruction instruction : pair.getInstructions()) {
                    if (leavesSwitch(instruction)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** The breaks of a loop or of a switch inside a case leave that statement, not the switch of the cases. */
    private static boolean leavesSwitch(Instruction labeled) {
        Instruction instruction = labeled instanceof FastLabel label && label.getInstruction() != null
                ? label.getInstruction() : labeled;
        switch (instruction.getOpcode()) {
        case FastConstants.GOTO_BREAK, FastConstants.IF_BREAK:
            return true;
        case FastConstants.WHILE, FastConstants.DO_WHILE, FastConstants.INFINITE_LOOP, FastConstants.FOR, FastConstants.FOREACH,
             FastConstants.SWITCH, FastConstants.SWITCH_ENUM, FastConstants.SWITCH_STRING:
            return false;
        default:
            for (List<Instruction> nested : TryWithResourcesReconstructor.nestedLists(instruction)) {
                for (Instruction inner : nested) {
                    if (leavesSwitch(inner)) {
                        return true;
                    }
                }
            }
            return false;
        }
    }

    private static boolean isStatement(List<Instruction> fastList, FastSwitch fs) {
        boolean[] found = new boolean[1];
        forEachList(fastList, list -> found[0] |= list.contains(fs));
        return found[0];
    }

    /**
     * A switch statement on patterns must be exhaustive. The default case is kept even if its code
     * was left after the switch.
     */
    private static void addEmptyDefault(FastSwitch fs) {
        FastSwitch.Pair[] pairs = fs.getPairs();
        for (FastSwitch.Pair pair : pairs) {
            if (pair.isDefault()) {
                if (pair.getInstructions() == null) {
                    pair.setInstructions(new ArrayList<>());
                }
                return;
            }
        }
        FastSwitch.Pair[] extended = java.util.Arrays.copyOf(pairs, pairs.length + 1);
        FastSwitch.Pair last = pairs[pairs.length - 1];
        FastSwitch.Pair empty = new FastSwitch.Pair(true, 0, last.getOffset() + 1);
        empty.setInstructions(new ArrayList<>());
        extended[pairs.length] = empty;
        fs.setPairs(extended);
    }

    /** An exhaustive switch gets a default case throwing MatchException, which source code does not have. */
    private static boolean removeMatchExceptionDefault(ClassFile classFile, LocalVariables localVariables, FastSwitch fs,
            PatternSwitchSelector selector) {
        ConstantPool cp = classFile.getConstantPool();
        FastSwitch.Pair[] pairs = fs.getPairs();
        for (int i = 0; i < pairs.length; i++) {
            List<Instruction> instructions = pairs[i].getInstructions();
            // The compiler puts the default it adds first; the default of the user, after the patterns, is kept
            if (i == 0 && pairs[i].isDefault() && instructions != null && instructions.size() == 1
                    && coversSelector(classFile, selector.getReturnedSignature(classFile, localVariables), selector, pairs)
                    && instructions.get(0) instanceof AThrow thrown && thrown.getValueref() instanceof InvokeNew created
                    && created.getArgs().stream().allMatch(AConstNull.class::isInstance)
                    && "java/lang/MatchException".equals(cp.getConstantClassName(cp.getConstantMethodref(created.getIndex()).getClassIndex()))) {
                FastSwitch.Pair[] remaining = new FastSwitch.Pair[pairs.length - 1];
                System.arraycopy(pairs, 0, remaining, 0, i);
                System.arraycopy(pairs, i + 1, remaining, i, pairs.length - i - 1);
                fs.setPairs(remaining);
                return true;
            }
        }
        return false;
    }

    /**
     * The compiler adds the default only to a switch over a sealed type or an enum whose labels cover it:
     * a default thrown by the user in front of labels that do not is the user's own.
     */
    private static boolean coversSelector(ClassFile classFile, String signature, PatternSwitchSelector selector,
            FastSwitch.Pair[] pairs) {
        if (signature == null || !signature.startsWith("L")) {
            return false;
        }
        int end = signature.indexOf('<') == -1 ? signature.length() - 1 : signature.indexOf('<');
        String name = signature.substring(1, end);
        Loader loader = classFile.getLoader();
        try {
            if (loader == null || !loader.canLoad(name + StringConstants.CLASS_FILE_SUFFIX)) {
                return false;
            }
            JavaClass selectorType = ClassFileReader.load(loader, name + StringConstants.CLASS_FILE_SUFFIX);
            if (selectorType == null) {
                return false;
            }
            ConstantPool cp = classFile.getConstantPool();
            Set<String> classLabels = new HashSet<>();
            int constantLabels = 0;
            for (FastSwitch.Pair pair : pairs) {
                int index = pair.isDefault() ? -1 : selector.getLabelConstantIndex(pair.getKey());
                if (index >= 0 && cp.get(index) instanceof ConstantClass) {
                    classLabels.add(cp.getConstantClassName(index));
                } else if (index >= 0 && cp.get(index) instanceof org.apache.bcel.classfile.ConstantString) {
                    constantLabels++;
                }
            }
            if (selectorType.isEnum()) {
                long constants = java.util.Arrays.stream(selectorType.getFields()).filter(field -> field.isEnum()).count();
                return constantLabels >= constants;
            }
            for (var attribute : selectorType.getAttributes()) {
                if (attribute instanceof PermittedSubclasses permitted) {
                    for (int classIndex : permitted.getClasses()) {
                        String permittedName = selectorType.getConstantPool().getConstantString(classIndex,
                                org.apache.bcel.Const.CONSTANT_Class).replace('.', '/');
                        if (!classLabels.contains(permittedName)) {
                            return false;
                        }
                    }
                    return true;
                }
            }
            return false;
        } catch (IOException e) {
            return false;
        }
    }

    private static LocalVariable bindingOf(LocalVariables localVariables, Instruction first, PatternSwitchSelector selector) {
        Instruction instruction = first instanceof FastDeclaration declaration ? declaration.getInstruction() : first;
        if (instruction instanceof StoreInstruction store && isSelectorCopy(store.getValueref(), selector)) {
            return first instanceof FastDeclaration declaration ? declaration.getLv()
                    : localVariables.getLocalVariableWithIndexAndOffset(store.getIndex(), store.getOffset());
        }
        return null;
    }

    /** The binding is the selector, cast to the type of the label unless it is already of that type. */
    private static boolean isSelectorCopy(Instruction value, PatternSwitchSelector selector) {
        Instruction source = value instanceof CheckCast cast ? cast.getObjectref() : value;
        return source instanceof ALoad load && load.getIndex() == selector.getIndex();
    }

    private static boolean isConstantStore(Instruction instruction, int variableIndex) {
        Instruction store = instruction instanceof FastDeclaration declaration ? declaration.getInstruction() : instruction;
        return variableIndex >= 0 && store instanceof StoreInstruction s && s.getIndex() == variableIndex
                && s.getValueref() instanceof IConst;
    }

    private static void removeIf(List<Instruction> fastList, java.util.function.Predicate<Instruction> predicate) {
        forEachList(fastList, list -> list.removeIf(predicate));
    }

    /**
     * Replaces the temporary variable holding the selector by the expression it was assigned from,
     * if the assignment immediately precedes the switch and nothing else uses the variable.
     */
    private static void foldSelectorVariable(ClassFile classFile, List<Instruction> fastList, FastSwitch fs,
            PatternSwitchSelector selector) {
        List<Boolean> folded = new ArrayList<>();
        forEachList(fastList, list -> {
            int switchIndex = indexOfStatementContaining(list, fs);
            if (switchIndex < 1 || !folded.isEmpty() || !isDirectUse(list.get(switchIndex), fs)) {
                return;
            }
            Instruction previous = list.get(switchIndex - 1);
            Instruction store = previous instanceof FastDeclaration declaration ? declaration.getInstruction() : previous;
            if (!(store instanceof StoreInstruction assignment) || assignment.getIndex() != selector.getIndex()
                    || isUsedElsewhere(fastList, selector)) {
                return;
            }
            int from = switchIndex - 1;
            if (from > 0 && !acceptsNull(fs) && isRequireNonNull(classFile, list.get(from - 1), assignment.getValueref())) {
                from--;
            }
            fs.setTest(assignment.getValueref());
            list.subList(from, switchIndex).clear();
            folded.add(Boolean.TRUE);
        });
    }

    /** The statement is the switch itself or assigns/returns it, not a control flow statement around it. */
    private static boolean isDirectUse(Instruction statement, FastSwitch fs) {
        Instruction instruction = statement instanceof FastDeclaration declaration ? declaration.getInstruction() : statement;
        return instruction == fs || instruction instanceof ValuerefAttribute valueref && valueref.getValueref() == fs;
    }

    private static boolean isUsedElsewhere(List<Instruction> fastList, PatternSwitchSelector selector) {
        java.util.function.Predicate<IndexInstruction> uses = instruction ->
                instruction.getIndex() == selector.getIndex() && instruction instanceof LoadInstruction
                        && !(instruction instanceof StoreInstruction) && instruction != selector;
        for (Instruction instruction : fastList) {
            if (CheckLocalVariableUsedVisitor.visit(uses, instruction)) {
                return true;
            }
        }
        return false;
    }

    /** With a 'case null' the compiler adds no null check: a call before the switch was written by the user. */
    private static boolean acceptsNull(FastSwitch fs) {
        for (FastSwitch.Pair pair : fs.getPairs()) {
            if (!pair.isDefault() && pair.getKey() == -1) {
                return true;
            }
        }
        return false;
    }

    private static boolean isRequireNonNull(ClassFile classFile, Instruction instruction, Instruction selected) {
        Instruction call = instruction instanceof Pop pop ? pop.getObjectref() : instruction;
        if (call instanceof Invokestatic invoke && invoke.getArgs().size() == 1
                && invoke.getArgs().get(0) instanceof ALoad checked && selected instanceof ALoad assigned
                && checked.getIndex() == assigned.getIndex()) {
            ConstantPool cp = classFile.getConstantPool();
            var methodref = cp.getConstantMethodref(invoke.getIndex());
            return "java/util/Objects".equals(cp.getConstantClassName(methodref.getClassIndex()))
                    && "requireNonNull".equals(cp.getConstantUtf8(cp.getConstantNameAndType(methodref.getNameAndTypeIndex()).getNameIndex()));
        }
        return false;
    }

    private static int indexOfStatementContaining(List<Instruction> list, FastSwitch fs) {
        SearchInstructionByTypeVisitor<FastSwitch> visitor = new SearchInstructionByTypeVisitor<>(FastSwitch.class, candidate -> candidate == fs);
        for (int i = 0; i < list.size(); i++) {
            if (visitor.visit(list.get(i)) != null) {
                return i;
            }
        }
        return -1;
    }

    private static void forEachList(List<Instruction> list, Consumer<List<Instruction>> action) {
        action.accept(list);
        for (Instruction labeled : new ArrayList<>(list)) {
            Instruction instruction = labeled instanceof FastLabel label && label.getInstruction() != null
                    ? label.getInstruction() : labeled;
            if (instruction instanceof FastList fastList && fastList.getInstructions() != null) {
                forEachList(fastList.getInstructions(), action);
            }
            if (instruction instanceof FastTest2Lists test && test.getInstructions2() != null) {
                forEachList(test.getInstructions2(), action);
            }
            if (instruction instanceof FastTry fastTry) {
                for (FastCatch fastCatch : fastTry.getCatches()) {
                    forEachList(fastCatch.instructions(), action);
                }
                if (fastTry.getFinallyInstructions() != null) {
                    forEachList(fastTry.getFinallyInstructions(), action);
                }
            }
            if (instruction instanceof FastSwitch fastSwitch && fastSwitch.getPairs() != null) {
                for (FastSwitch.Pair pair : fastSwitch.getPairs()) {
                    if (pair.getInstructions() != null) {
                        forEachList(pair.getInstructions(), action);
                    }
                }
            }
        }
    }
}

