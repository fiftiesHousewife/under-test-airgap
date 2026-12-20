package io.github.fiftieshousewife.airgap.testbench.explore.paths.calls;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Constant;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

// Whether a way's conditions can't all hold: one false whatever the request, such as two different constants found
// equal, or two that contradict each other on the same sides, such as x == 1 with x != 1, or x == 1 with x == 2
final class Contradictions {

    private static final Map<String, String> OPPOSITE = opposites();

    private Contradictions() {
    }

    static boolean any(final List<Condition> conditions) {
        return conditions.stream()
                .anyMatch(one -> isFalse(one) || conditions.stream().anyMatch(other -> contradict(one, other)));
    }

    private static boolean isFalse(final Condition condition) {
        if (!isOnConstants(condition)) {
            return false;
        }
        final boolean same = same(held(condition.getLeft()), held(condition.getRight()));
        return "==".equals(condition.getOperator()) ? !same : "!=".equals(condition.getOperator()) && same;
    }

    private static boolean contradict(final Condition one, final Condition other) {
        if (!one.getLeft().equals(other.getLeft())) {
            return false;
        }
        if (isOnSameRight(one, other)) {
            return other.getOperator().equals(OPPOSITE.get(one.getOperator()));
        }
        return isEqualToConstant(one) && isEqualToConstant(other)
                && !same(held(one.getRight()), held(other.getRight()));
    }

    private static boolean isOnSameRight(final Condition one, final Condition other) {
        return one.getRight() != null && one.getRight().equals(other.getRight());
    }

    private static boolean isOnConstants(final Condition condition) {
        return condition.getLeft() instanceof Constant && condition.getRight() instanceof Constant;
    }

    private static boolean isEqualToConstant(final Condition condition) {
        return "==".equals(condition.getOperator()) && condition.getRight() instanceof Constant;
    }

    private static Object held(final Expression constant) {
        return ((Constant) constant).getHeld();
    }

    private static boolean same(final Object one, final Object other) {
        if (one instanceof Number && other instanceof Number) {
            return new BigDecimal(one.toString()).compareTo(new BigDecimal(other.toString())) == 0;
        }
        return Objects.equals(one, other);
    }

    private static Map<String, String> opposites() {
        final Map<String, String> opposites = new HashMap<>();
        for (final List<String> pair : Arrays.asList(Arrays.asList("==", "!="), Arrays.asList("<", ">="),
                Arrays.asList(">", "<="), Arrays.asList("in", "not in"))) {
            opposites.put(pair.get(0), pair.get(1));
            opposites.put(pair.get(1), pair.get(0));
        }
        return opposites;
    }
}
