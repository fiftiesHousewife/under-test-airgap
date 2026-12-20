package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import java.util.ArrayList;
import java.util.List;
import org.objectweb.asm.tree.AbstractInsnNode;

// The ways to each of a merge's values: for a value several instructions make, the ways to any of them
final class BranchWays {

    private BranchWays() {
    }

    static List<List<List<Condition>>> of(final List<List<AbstractInsnNode>> madeAt, final MethodConditions conditions,
            final MethodExpressions method) {
        final List<List<List<Condition>>> when = new ArrayList<>();
        for (final List<AbstractInsnNode> sources : madeAt) {
            final List<List<Condition>> ways = new ArrayList<>();
            sources.forEach(source -> ways.addAll(conditions.of(method.indexOf(source))));
            when.add(ways);
        }
        return when;
    }
}
