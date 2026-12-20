package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.Value;
import java.util.List;
import java.util.Optional;

// Whether conditions hold for a body: false as soon as one doesn't, else undecided while one can't be decided
final class Conditions {

    private final Evaluator evaluator;

    Conditions(final Evaluator evaluator) {
        this.evaluator = evaluator;
    }

    Optional<Boolean> all(final List<Condition> conditions) {
        boolean undecided = false;
        for (final Condition each : conditions) {
            final Optional<Boolean> holds = holds(each);
            if (holds.isPresent() && !holds.get()) {
                return holds;
            }
            undecided |= !holds.isPresent();
        }
        return undecided ? Optional.empty() : Optional.of(true);
    }

    Optional<Boolean> holds(final Condition condition) {
        final Value left = evaluator.of(condition.getLeft());
        final Value right = evaluator.of(condition.getRight());
        if (!left.isDecided() || !right.isDecided()) {
            return Optional.empty();
        }
        return Comparisons.holds(condition.getOperator(), left.held().orElse(null), right.held().orElse(null));
    }
}
