package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Merged;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.Value;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

// A value merged from branches. With each branch's conditions, the latest branch whose conditions hold, undecided
// while a later one's are; without them, the request's value where it was sent, else the branches' constant
final class Choices {

    private final Evaluator evaluator;

    Choices(final Evaluator evaluator) {
        this.evaluator = evaluator;
    }

    Value of(final Merged merged) {
        return merged.getWhen().isEmpty() ? sent(merged.getValues()) : chosen(merged);
    }

    private Value chosen(final Merged merged) {
        for (int each = merged.getValues().size() - 1; each >= 0; each--) {
            final Optional<Boolean> holds = anyWay(merged.getWhen().get(each));
            if (!holds.isPresent()) {
                return Value.undecided();
            }
            if (holds.get()) {
                return evaluator.of(merged.getValues().get(each));
            }
        }
        return Value.undecided();
    }

    private Optional<Boolean> anyWay(final List<List<Condition>> ways) {
        boolean undecided = false;
        for (final List<Condition> way : ways) {
            final Optional<Boolean> holds = new Conditions(evaluator).all(way);
            if (holds.orElse(false)) {
                return holds;
            }
            undecided |= !holds.isPresent();
        }
        return undecided ? Optional.empty() : Optional.of(false);
    }

    private Value sent(final List<Expression> values) {
        for (final Expression each : values) {
            final Value value = each instanceof Constant ? Value.of(null) : evaluator.of(each);
            if (!value.isDecided() || isSent(value)) {
                return value;
            }
        }
        return Value.of(values.stream()
                .filter(Constant.class::isInstance)
                .map(each -> ((Constant) each).getHeld())
                .filter(Objects::nonNull)
                .reduce((ignored, later) -> later)
                .orElse(null));
    }

    private static boolean isSent(final Value value) {
        return value.held().filter(held -> !Boolean.FALSE.equals(held)).isPresent();
    }
}
