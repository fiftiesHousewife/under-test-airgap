package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

// Whether the side of a gate whose condition is given was taken, by a comparison's outcome: a jump's relation held
// or not, or a call's boolean result, which has no relation and counts as != 0. The relation names the operator of
// the jump's side; the other side holds its opposite. Nothing for a result that is neither true nor false, or a side
// testing neither
final class SideTests {

    private static final Map<String, String> OPERATORS = new HashMap<>();
    private static final Map<String, String> OPPOSITES = new HashMap<>();

    static {
        OPERATORS.put("eq", "==");
        OPERATORS.put("ne", "!=");
        OPERATORS.put("lt", "<");
        OPERATORS.put("ge", ">=");
        OPERATORS.put("gt", ">");
        OPERATORS.put("le", "<=");
        OPERATORS.put("null", "==");
        OPERATORS.put("nonnull", "!=");
        OPPOSITES.put("==", "!=");
        OPPOSITES.put("!=", "==");
        OPPOSITES.put("<", ">=");
        OPPOSITES.put(">=", "<");
        OPPOSITES.put(">", "<=");
        OPPOSITES.put("<=", ">");
    }

    private SideTests() {
    }

    static Optional<Boolean> taken(final Outcome outcome, final Condition when) {
        final Optional<Boolean> held = held(outcome);
        if (when == null || !held.isPresent()) {
            return Optional.empty();
        }
        final String tested = OPERATORS.getOrDefault(outcome.getRelation(), "!=");
        if (when.getOperator().equals(tested)) {
            return held;
        }
        return when.getOperator().equals(OPPOSITES.get(tested)) ? held.map(h -> !h) : Optional.empty();
    }

    private static Optional<Boolean> held(final Outcome outcome) {
        final String result = outcome.getResult();
        return "true".equals(result) || "false".equals(result) ? Optional.of(Boolean.valueOf(result))
                : Optional.empty();
    }
}
