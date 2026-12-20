package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.Parts;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.CallOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.JsonKey;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Merged;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Unknown;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.kinds.RowRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.kinds.UndecidedCause;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

// Why a path is undecided: the innermost part of its first undecided condition that can't be decided, by what it is.
// A part with a known cause comes before one without, such as a lambda, which is never evaluated alone
final class Causes {

    private static final Map<String, UndecidedCause> BY_WHY = byWhy();
    private static final Map<Class<?>, Function<Expression, UndecidedCause>> BY_KIND = byKind();
    private final Evaluator evaluator;

    Causes(final Evaluator evaluator) {
        this.evaluator = evaluator;
    }

    UndecidedCause of(final List<Condition> conditions) {
        final Conditions holding = new Conditions(evaluator);
        return conditions.stream()
                .filter(condition -> !holding.holds(condition).isPresent())
                .findFirst()
                .map(this::of)
                .orElse(UndecidedCause.OTHER);
    }

    private UndecidedCause of(final Condition condition) {
        return of(condition.getLeft()).orElseGet(() -> of(condition.getRight()).orElse(UndecidedCause.OTHER));
    }

    private Optional<UndecidedCause> of(final Expression expression) {
        if (expression == null || evaluator.of(expression).isDecided()) {
            return Optional.empty();
        }
        return Optional.of(partsRead(expression).stream()
                .map(this::of)
                .filter(inner -> inner.isPresent() && inner.get() != UndecidedCause.OTHER)
                .findFirst()
                .map(Optional::get)
                .orElseGet(() -> own(expression)));
    }

    // A row read finds its row by its arguments alone: what it is called on, the repository, isn't evaluated
    private static List<Expression> partsRead(final Expression expression) {
        return expression instanceof CallOf && RowRead.kindOf((CallOf) expression).isPresent()
                ? ((CallOf) expression).getArguments() : Parts.inside(expression);
    }

    private static UndecidedCause own(final Expression expression) {
        return BY_KIND.getOrDefault(expression.getClass(), ignored -> UndecidedCause.OTHER).apply(expression);
    }

    private static Map<Class<?>, Function<Expression, UndecidedCause>> byKind() {
        final Map<Class<?>, Function<Expression, UndecidedCause>> causes = new HashMap<>();
        causes.put(Unknown.class, each -> BY_WHY.getOrDefault(((Unknown) each).getWhy(), UndecidedCause.NOT_READ));
        causes.put(Merged.class, each -> ((Merged) each).getWhen().isEmpty() ? UndecidedCause.MERGE_WITHOUT_CONDITIONS
                : UndecidedCause.OTHER);
        causes.put(CallOf.class, each -> RowRead.kindOf((CallOf) each).isPresent() ? UndecidedCause.ROW_NOT_MADE
                : UndecidedCause.CALL_NOT_RUN);
        causes.put(JsonKey.class, ignored -> UndecidedCause.KEYS);
        return causes;
    }

    private static Map<String, UndecidedCause> byWhy() {
        final Map<String, UndecidedCause> causes = new HashMap<>();
        causes.put("too large", UndecidedCause.SIZE_BOUND);
        causes.put("merged", UndecidedCause.MERGE_WITHOUT_CONDITIONS);
        causes.put("loop", UndecidedCause.LOOP);
        return causes;
    }
}
