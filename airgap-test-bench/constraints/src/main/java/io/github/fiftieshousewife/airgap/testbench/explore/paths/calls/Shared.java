package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// One instance of each condition, and of each side of one, that a kept way holds, as the spike of the explorer's
// core keeps: equal ones are then the same object, so comparing ways, as the reductions do for every pair to a site,
// stops at the first check instead of walking both expressions
final class Shared {

    private final Map<Expression, Expression> expressions = new HashMap<>();
    private final Map<Condition, Condition> conditions = new HashMap<>();

    PathTo of(final PathTo path) {
        final List<Condition> shared = path.getConditions().stream()
                .map(this::of)
                .collect(Collectors.toList());
        return new PathTo(shared, path.getSite());
    }

    private Condition of(final Condition condition) {
        final Condition known = conditions.get(condition);
        if (known != null) {
            return known;
        }
        final Condition shared = new Condition(condition.getOperator(), of(condition.getLeft()),
                of(condition.getRight()));
        conditions.put(shared, shared);
        return shared;
    }

    private Expression of(final Expression expression) {
        return expression == null ? null : expressions.computeIfAbsent(expression, each -> each);
    }
}
