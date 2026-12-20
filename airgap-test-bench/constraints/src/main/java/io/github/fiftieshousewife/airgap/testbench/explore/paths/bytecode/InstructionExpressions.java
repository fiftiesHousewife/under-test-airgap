package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Arithmetic;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Concat;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Made;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.StaticField;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Unknown;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

// The expression one instruction makes, from the expressions of the values it takes
final class InstructionExpressions {

    private final MethodExpressions method;
    private final FieldReads fields;
    private KnownValues knownValues = KnownValues.NONE;

    InstructionExpressions(final MethodExpressions method) {
        this.method = method;
        this.fields = new FieldReads(method);
    }

    void knownValuesFrom(final KnownValues values) {
        this.knownValues = values;
    }

    Expression of(final AbstractInsnNode instruction) {
        final Optional<Expression> constant = Constants.of(instruction);
        if (constant.isPresent()) {
            return constant.get();
        }
        final int at = method.indexOf(instruction);
        final Optional<String> operator = Operators.of(instruction.getOpcode());
        if (operator.isPresent()) {
            return arithmetic(at, operator.get(), Operators.takesTwo(instruction.getOpcode()));
        }
        if (Operators.passesOn(instruction.getOpcode())) {
            return method.onStack(at, 0);
        }
        return ofKind(instruction, at);
    }

    private Expression ofKind(final AbstractInsnNode instruction, final int at) {
        if (instruction instanceof VarInsnNode) {
            return local((VarInsnNode) instruction);
        }
        if (instruction instanceof FieldInsnNode) {
            return field((FieldInsnNode) instruction, at);
        }
        if (instruction instanceof MethodInsnNode) {
            return call((MethodInsnNode) instruction, at);
        }
        return made(instruction, at);
    }

    private Expression made(final AbstractInsnNode instruction, final int at) {
        if (instruction instanceof InvokeDynamicInsnNode) {
            return dynamic((InvokeDynamicInsnNode) instruction, at);
        }
        if (instruction.getOpcode() == Opcodes.NEW) {
            return new Made(((TypeInsnNode) instruction).desc, at);
        }
        if (instruction.getOpcode() == Opcodes.ANEWARRAY) {
            return new Made(String.format(Locale.ROOT, "%s[]", ((TypeInsnNode) instruction).desc), at);
        }
        return new Unknown(String.format(Locale.ROOT, "opcode %d", instruction.getOpcode()));
    }

    private Expression local(final VarInsnNode variable) {
        return variable.getOpcode() >= Opcodes.ISTORE ? method.onStack(method.indexOf(variable), 0)
                : method.local(variable, variable.var);
    }

    private Expression field(final FieldInsnNode field, final int at) {
        return field.getOpcode() == Opcodes.GETFIELD ? fields.of(field.name, method.onStack(at, 0), at)
                : staticField(new StaticField(field.owner, field.name));
    }

    private Expression staticField(final StaticField field) {
        return knownValues.ofStatic(field).orElse(field);
    }

    private Expression arithmetic(final int at, final String operator, final boolean twoSides) {
        return twoSides ? new Arithmetic(operator, method.onStack(at, 1), method.onStack(at, 0))
                : new Arithmetic(operator, method.onStack(at, 0), null);
    }

    // The JDK's string concatenation, from Java 9, whose recipe is the bootstrap method's first argument; and a
    // lambda, whose body is the second
    private Expression dynamic(final InvokeDynamicInsnNode dynamic, final int at) {
        if (Lambdas.isLambda(dynamic)) {
            return Lambdas.of(dynamic, method.arguments(at, Type.getArgumentTypes(dynamic.desc).length));
        }
        if (!"makeConcatWithConstants".equals(dynamic.name) || dynamic.bsmArgs.length == 0) {
            return new Unknown(dynamic.name);
        }
        final int count = Type.getArgumentTypes(dynamic.desc).length;
        return new Concat(String.valueOf(dynamic.bsmArgs[0]), method.arguments(at, count));
    }

    private Expression call(final MethodInsnNode call, final int at) {
        final Optional<String> woven = FieldReads.wovenRead(call);
        if (woven.isPresent()) {
            return fields.of(woven.get(), method.onStack(at, 0), at);
        }
        final int count = Type.getArgumentTypes(call.desc).length;
        final List<Expression> arguments = method.arguments(at, count);
        final CallOf made = CallOf.builder()
                .owner(call.owner)
                .name(call.name)
                .descriptor(call.desc)
                .arguments(arguments)
                .receiver(call.getOpcode() == Opcodes.INVOKESTATIC ? null : method.onStack(at, count))
                .build();
        return knownValues.of(made).orElse(made);
    }
}
