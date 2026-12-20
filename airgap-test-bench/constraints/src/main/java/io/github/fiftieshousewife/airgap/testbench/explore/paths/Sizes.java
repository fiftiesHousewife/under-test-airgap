package io.github.fiftieshousewife.airgap.testbench.explore.paths;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Lambda;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Made;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

/**
 * Whether an expression is larger than a bound, counted as {@link Expression#size()} counts, but stopping at the
 * bound: an expression whose parts are shared may be far too large to count whole.
 */
public final class Sizes {

    private Sizes() {
    }

    /**
     * @param bound the most parts allowed
     * @return whether it has more parts than the bound
     */
    public static boolean exceeds(final Expression expression, final int bound) {
        final Deque<Expression> left = new ArrayDeque<>();
        left.push(expression);
        int counted = 0;
        while (!left.isEmpty()) {
            counted++;
            if (counted > bound) {
                return true;
            }
            partsOf(left.pop()).stream().filter(Objects::nonNull).forEach(left::push);
        }
        return false;
    }

    private static List<Expression> partsOf(final Expression expression) {
        if (expression instanceof Lambda) {
            return ((Lambda) expression).getCaptured();
        }
        if (expression instanceof Made) {
            return new ArrayList<>(((Made) expression).getFields().values());
        }
        return Parts.inside(expression);
    }
}
