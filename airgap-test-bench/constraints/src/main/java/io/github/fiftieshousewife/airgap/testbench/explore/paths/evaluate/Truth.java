package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.Value;
import java.math.BigDecimal;
import java.util.Optional;

// Bytecode holds a boolean as an int, so a call's true is 1; and numbers of any boxed type compare by value
final class Truth {

    private Truth() {
    }

    static Value of(final boolean holds) {
        return Value.of(holds ? 1 : 0);
    }

    static Optional<BigDecimal> number(final Object value) {
        if (value instanceof Boolean) {
            return Optional.of((Boolean) value ? BigDecimal.ONE : BigDecimal.ZERO);
        }
        if (value instanceof Character) {
            return Optional.of(BigDecimal.valueOf((Character) value));
        }
        return value instanceof Number ? Optional.of(new BigDecimal(value.toString())) : Optional.empty();
    }

    static boolean same(final Object left, final Object right) {
        final Optional<BigDecimal> leftNumber = number(left);
        final Optional<BigDecimal> rightNumber = number(right);
        if (leftNumber.isPresent() && rightNumber.isPresent()) {
            return leftNumber.get().compareTo(rightNumber.get()) == 0;
        }
        return left == null ? right == null : left.equals(right);
    }
}
