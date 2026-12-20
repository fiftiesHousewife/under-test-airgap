package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.MethodConditions;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.StaticField;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Unknown;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

// What a class's static initialiser stores in a static field, read once: a constant, or an object it made, such as
// an enum's constant, given what its constructor stored, so a field of it reads as its value. A value that depends on
// anything but constants is left unknown
final class StaticValues {

    private static final String INITIALISER = "<clinit>";
    private final Summaries summaries;
    private final Map<String, Optional<Expression>> read = new HashMap<>();

    StaticValues(final Summaries summaries) {
        this.summaries = summaries;
    }

    Optional<Expression> of(final StaticField field) {
        final String key = String.format(Locale.ROOT, "%s.%s", field.getOwner(), field.getName());
        if (!read.containsKey(key)) {
            read.put(key, Optional.empty());
            read.put(key, stored(field));
        }
        return read.get(key);
    }

    private Optional<Expression> stored(final StaticField field) {
        final Optional<MethodNode> initialiser = summaries.methodOf(new Called(field.getOwner(), INITIALISER, "()V"));
        if (!initialiser.isPresent()) {
            return Optional.empty();
        }
        try {
            final MethodConditions conditions = MethodConditions.of(field.getOwner(), initialiser.get(),
                    summaries.knownValues(Summaries.MOST_DEPTH));
            return storedIn(conditions, field.getName());
        } catch (AnalyzerException unreadable) {
            return Optional.empty();
        }
    }

    private Optional<Expression> storedIn(final MethodConditions conditions, final String name)
            throws AnalyzerException {
        for (int at = 0; at < conditions.getMethod().instructions.size(); at++) {
            if (stores(conditions.getMethod().instructions.get(at), name)) {
                final Expression stored = conditions.getExpressions().onStack(at, 0);
                final Optional<Expression> contents = new Contents(conditions).of(stored);
                final Expression value = contents.isPresent() ? contents.get()
                        : new MadeArguments(summaries, conditions, Summaries.MOST_DEPTH - 1).filled(stored);
                return Optional.of(value).filter(StaticValues::isConstant);
            }
        }
        return Optional.empty();
    }

    private static boolean stores(final AbstractInsnNode instruction, final String name) {
        return instruction.getOpcode() == Opcodes.PUTSTATIC && name.equals(((FieldInsnNode) instruction).name);
    }

    private static boolean isConstant(final Expression value) {
        return !(value instanceof Unknown) && !value.readsParameters();
    }
}
