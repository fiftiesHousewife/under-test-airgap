package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.Pruned;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Merged;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Parameter;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Unknown;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.Frame;
import org.objectweb.asm.tree.analysis.SourceInterpreter;
import org.objectweb.asm.tree.analysis.SourceValue;

/**
 * The expression each value on a method's stack is, by instruction: each value followed back through the instructions
 * that made it, to the method's parameters and constants. A value larger than a bound is unknown, and so is one an
 * instruction makes from itself, round a loop.
 */
public final class MethodExpressions {

    private static final int MOST_MERGED = 4;
    private final MethodNode method;
    private final Frame<SourceValue>[] frames;
    private final InstructionExpressions instructions = new InstructionExpressions(this);
    private final Map<AbstractInsnNode, Expression> built = new HashMap<>();
    private final Set<AbstractInsnNode> making = new HashSet<>();
    private MethodConditions conditions;
    private int merging;

    private MethodExpressions(final MethodNode method, final Frame<SourceValue>[] frames) {
        this.method = method;
        this.frames = frames;
    }

    /**
     * @param owner the internal name of the method's class
     * @param method the method, with its code
     * @return the expressions of its values
     * @throws AnalyzerException if the method's bytecode can't be analysed
     */
    public static MethodExpressions of(final String owner, final MethodNode method) throws AnalyzerException {
        return new MethodExpressions(method, new Analyzer<>(new SourceInterpreter()).analyze(owner, method));
    }

    /**
     * @param at an instruction's index
     * @param below how many values are above the one wanted on the stack before the instruction runs: 0 for the top
     * @return the expression of that value, or an unknown one where the instruction is never reached
     */
    public Expression onStack(final int at, final int below) {
        final Frame<SourceValue> frame = frames[at];
        if (frame == null || below >= frame.getStackSize()) {
            return new Unknown("unreached");
        }
        return of(frame.getStack(frame.getStackSize() - 1 - below));
    }

    /**
     * @param at an instruction's index
     * @param count how many values it takes from the stack
     * @return their expressions, deepest first: a call's arguments in the order written
     */
    public List<Expression> arguments(final int at, final int count) {
        final List<Expression> arguments = new ArrayList<>();
        for (int each = count - 1; each >= 0; each--) {
            arguments.add(onStack(at, each));
        }
        return arguments;
    }

    Expression local(final AbstractInsnNode load, final int slot) {
        final Frame<SourceValue> frame = frames[method.instructions.indexOf(load)];
        final SourceValue stored = frame.getLocal(slot);
        return stored.insns.isEmpty() ? new Parameter(slot) : of(stored);
    }

    // The conditions each branch of a merge is taken under, once the method's conditions are read; and what each
    // call returns
    void conditionsFrom(final MethodConditions read, final KnownValues knownValues) {
        this.conditions = read;
        instructions.knownValuesFrom(knownValues);
    }

    AbstractInsnNode instruction(final int at) {
        return method.instructions.get(at);
    }

    int indexOf(final AbstractInsnNode instruction) {
        return method.instructions.indexOf(instruction);
    }

    private Expression of(final SourceValue value) {
        final List<AbstractInsnNode> sources = new ArrayList<>(value.insns);
        sources.sort(Comparator.comparingInt(method.instructions::indexOf));
        final List<Expression> values = new ArrayList<>();
        final List<List<AbstractInsnNode>> madeAt = new ArrayList<>();
        for (final AbstractInsnNode source : sources) {
            final Expression each = made(source);
            final int known = values.indexOf(each);
            if (known < 0) {
                values.add(each);
                madeAt.add(new ArrayList<>());
            }
            madeAt.get(known < 0 ? values.size() - 1 : known).add(source);
        }
        return values.size() == 1 ? values.get(0) : merged(values, madeAt);
    }

    private Expression merged(final List<Expression> values, final List<List<AbstractInsnNode>> madeAt) {
        if (values.size() > MOST_MERGED) {
            return new Unknown("merged");
        }
        final Merged bare = new Merged(values);
        if (conditions == null || merging > 2) {
            return Pruned.bounded(bare);
        }
        merging++;
        try {
            return Pruned.bounded(BranchWays.of(madeAt, conditions, this)
                    .map(when -> new Merged(values, when))
                    .orElse(bare));
        } finally {
            merging--;
        }
    }

    private Expression made(final AbstractInsnNode source) {
        final Expression known = built.get(source);
        if (known != null) {
            return known;
        }
        if (!making.add(source)) {
            return new Unknown("loop");
        }
        final Expression expression = Pruned.bounded(instructions.of(source));
        making.remove(source);
        built.put(source, expression);
        return expression;
    }
}
