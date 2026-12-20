package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.objectweb.asm.tree.AbstractInsnNode;

// The ways to each of a merge's values: for a value several instructions make, the ways to any of them. As in the
// spike of the explorer's core, a value with more than four ways, or a way of more than eight conditions, leaves the
// merge without its conditions, so a merge stays small enough to put into every caller
final class BranchWays {

    static final int MOST_WAYS = 4;
    static final int MOST_CONDITIONS = 8;

    private BranchWays() {
    }

    static Optional<List<List<List<Condition>>>> of(final List<List<AbstractInsnNode>> madeAt,
            final MethodConditions conditions, final MethodExpressions method) {
        final List<List<List<Condition>>> when = new ArrayList<>();
        for (final List<AbstractInsnNode> sources : madeAt) {
            final List<List<Condition>> ways = new ArrayList<>();
            sources.forEach(source -> ways.addAll(conditions.of(method.indexOf(source))));
            if (ways.size() > MOST_WAYS || ways.stream().anyMatch(way -> way.size() > MOST_CONDITIONS)) {
                return Optional.empty();
            }
            when.add(ways);
        }
        return Optional.of(when);
    }
}
