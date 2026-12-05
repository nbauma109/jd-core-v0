package jd.core.process.analyzer.classfile.reconstructor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import jd.core.model.classfile.ClassFile;
import jd.core.model.classfile.ConstantPool;
import jd.core.model.classfile.LocalVariable;
import jd.core.model.classfile.LocalVariables;
import jd.core.model.classfile.Method;
import jd.core.model.instruction.bytecode.instruction.IndexInstruction;
import jd.core.model.instruction.bytecode.instruction.Instruction;
import jd.core.model.instruction.bytecode.instruction.LambdaInstruction;
import jd.core.util.SignatureUtil;

/**
 * The body of a lambda is written with the names of the parameters of its method holding the captured values: they take
 * the names of the captured variables. Without debug information, both have names made up separately, once the variables
 * of the enclosing method are known.
 */
public final class LambdaCaptureNameReconstructor {

    private LambdaCaptureNameReconstructor() {
    }

    /** Names the captured parameters of the lambdas of the method, then the ones of the lambdas they hold. */
    public static void reconstruct(ClassFile classFile, Method method) {
        for (LambdaInstruction lambda : method.getLambdas()) {
            if (lambda.getMethod().getLocalVariables() != null && !lambda.getMethod().containsError()) {
                nameCapturedParameters(classFile.getConstantPool(), method.getLocalVariables(), lambda);
                reconstruct(classFile, lambda.getMethod());
            }
        }
    }

    private static void nameCapturedParameters(ConstantPool constants, LocalVariables enclosing,
            LambdaInstruction lambda) {
        Method method = lambda.getMethod();
        List<String> signatures = SignatureUtil.getParameterSignatures(
                constants.getConstantUtf8(method.getDescriptorIndex()));
        List<Instruction> arguments = lambda.getCapturedArguments();
        // An instance lambda captures 'this' first, which is not one of its parameters
        int first = method.isStatic() ? 0 : 1;
        int slot = first;
        Set<LocalVariable> captured = new HashSet<>();
        for (int i = first; i < arguments.size(); i++) {
            if (arguments.get(i) instanceof IndexInstruction load) {
                LocalVariable source = enclosing.getLocalVariableWithIndexAndOffset(load.getIndex(), load.getOffset());
                LocalVariable parameter = method.getLocalVariables().getLocalVariableWithIndexAndOffset(slot, 0);
                if (source != null && parameter != null) {
                    rename(constants, enclosing, lambda, parameter, source.getNameIndex(), captured);
                    captured.add(parameter);
                }
            }
            String signature = signatures.get(i - first);
            slot += "J".equals(signature) || "D".equals(signature) ? 2 : 1;
        }
    }

    /** Gives the name to the parameter, and another one to the variables of the lambda which have it. */
    private static void rename(ConstantPool constants, LocalVariables enclosing, LambdaInstruction lambda,
            LocalVariable parameter, int nameIndex, Set<LocalVariable> captured) {
        String formerName = parameter.getName(constants);
        String name = constants.getConstantUtf8(nameIndex);
        if (name.equals(formerName)) {
            return;
        }
        LocalVariables variables = lambda.getMethod().getLocalVariables();
        List<LocalVariable> clashing = new ArrayList<>();
        for (int i = 0; i < variables.size(); i++) {
            LocalVariable variable = variables.getLocalVariableAt(i);
            if (variable != parameter && !captured.contains(variable) && name.equals(variable.getName(constants))) {
                clashing.add(variable);
            }
        }
        parameter.setNameIndex(nameIndex);
        if (!clashing.isEmpty()) {
            // A lambda cannot declare the name of a variable of its enclosing method either
            Set<String> names = names(constants, enclosing);
            names.addAll(names(constants, variables));
            String newName = names.contains(formerName) ? unusedName(name, names) : formerName;
            int newNameIndex = constants.addConstantUtf8(newName);
            clashing.forEach(variable -> variable.setNameIndex(newNameIndex));
            lambda.renameParameter(name, newName);
        }
    }

    private static Set<String> names(ConstantPool constants, LocalVariables variables) {
        Set<String> names = new HashSet<>();
        for (int i = 0; i < variables.size(); i++) {
            names.add(variables.getLocalVariableAt(i).getName(constants));
        }
        return names;
    }

    private static String unusedName(String name, Set<String> names) {
        int suffix = 1;
        while (names.contains(name + '_' + suffix)) {
            suffix++;
        }
        return name + '_' + suffix;
    }
}
