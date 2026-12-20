package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode.MethodConditions;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Parameter;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

// What a constructor stores in the fields of the object it makes, in terms of its parameters: its own stores, and
// those of the superclass's or the same class's constructor it calls first, as an exception passes its code to its
// superclass
final class Stores {

    private static final Parameter THIS = new Parameter(0);
    private final Summaries summaries;
    private final MethodConditions conditions;
    private final int depth;

    Stores(final Summaries summaries, final MethodConditions conditions, final int depth) {
        this.summaries = summaries;
        this.conditions = conditions;
        this.depth = depth;
    }

    Map<String, Expression> of() throws AnalyzerException {
        final Map<String, Expression> stored = new HashMap<>();
        if (!"<init>".equals(conditions.getMethod().name)) {
            return stored;
        }
        final InsnList instructions = conditions.getMethod().instructions;
        for (int at = 0; at < instructions.size(); at++) {
            stored.putAll(storedAt(instructions.get(at), at));
        }
        return stored;
    }

    private Map<String, Expression> storedAt(final AbstractInsnNode each, final int at) throws AnalyzerException {
        if (each.getOpcode() == Opcodes.PUTFIELD && THIS.equals(conditions.getExpressions().onStack(at, 1))) {
            return Collections.singletonMap(((FieldInsnNode) each).name, conditions.getExpressions().onStack(at, 0));
        }
        return isConstructorOnThis(each, at) ? chained((MethodInsnNode) each, at) : Collections.emptyMap();
    }

    private boolean isConstructorOnThis(final AbstractInsnNode each, final int at) {
        return each instanceof MethodInsnNode && "<init>".equals(((MethodInsnNode) each).name)
                && THIS.equals(Actuals.at(conditions, (MethodInsnNode) each, at).getReceiver());
    }

    private Map<String, Expression> chained(final MethodInsnNode constructor, final int at)
            throws AnalyzerException {
        final Map<String, Expression> stored = new HashMap<>();
        summaries.of(new Called(constructor.owner, constructor.name, constructor.desc), depth + 1).getStored()
                .forEach((name, value) -> stored.put(name, value.with(Actuals.of(
                        Actuals.at(conditions, constructor, at), summaries.knownValues(depth)))));
        return stored;
    }
}
