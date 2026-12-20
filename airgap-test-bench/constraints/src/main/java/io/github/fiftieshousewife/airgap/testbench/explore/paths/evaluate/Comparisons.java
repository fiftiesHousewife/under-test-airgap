package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.Thrown;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.IntPredicate;

// Whether a condition's operator holds between two decided values: an order compares numbers only; in and not in a
// constant set; is not a JSON kind
final class Comparisons {

    private static final Map<String, BiFunction<Object, Object, Optional<Boolean>>> BY_OPERATOR = operators();

    private Comparisons() {
    }

    static Optional<Boolean> holds(final String operator, final Object left, final Object right) {
        return BY_OPERATOR.containsKey(operator) ? BY_OPERATOR.get(operator).apply(left, right) : Optional.empty();
    }

    private static Map<String, BiFunction<Object, Object, Optional<Boolean>>> operators() {
        final Map<String, BiFunction<Object, Object, Optional<Boolean>>> operators = new HashMap<>();
        operators.put("==", (left, right) -> Optional.of(Truth.same(left, right)));
        operators.put("!=", (left, right) -> Optional.of(!Truth.same(left, right)));
        operators.put("<", ordered(order -> order < 0));
        operators.put("<=", ordered(order -> order <= 0));
        operators.put(">", ordered(order -> order > 0));
        operators.put(">=", ordered(order -> order >= 0));
        operators.put("in", Comparisons::in);
        operators.put("not in", (left, right) -> in(left, right).map(holds -> !holds));
        operators.put("is not", (left, kind) -> Optional.of(!JsonKinds.is(left, String.valueOf(kind))));
        operators.put("throws", (left, ignored) -> Optional.of(left instanceof Thrown));
        return operators;
    }

    private static BiFunction<Object, Object, Optional<Boolean>> ordered(final IntPredicate order) {
        return (left, right) -> {
            final Optional<BigDecimal> leftNumber = Truth.number(left);
            final Optional<BigDecimal> rightNumber = Truth.number(right);
            return leftNumber.isPresent() && rightNumber.isPresent()
                    ? Optional.of(order.test(leftNumber.get().compareTo(rightNumber.get())))
                    : Optional.empty();
        };
    }

    private static Optional<Boolean> in(final Object value, final Object set) {
        if (!(set instanceof Collection)) {
            return Optional.empty();
        }
        return Optional.of(((Collection<?>) set).stream().anyMatch(each -> Truth.same(each, value)));
    }
}
