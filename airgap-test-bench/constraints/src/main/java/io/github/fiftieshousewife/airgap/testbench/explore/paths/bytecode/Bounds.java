package io.github.fiftieshousewife.airgap.testbench.explore.paths.bytecode;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Expression;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions.Unknown;

// The largest expression kept: a larger one, as a value built round many branches grows, is unknown
final class Bounds {

    static final int MOST_SIZE = 150;

    private Bounds() {
    }

    static Expression bounded(final Expression expression) {
        return expression.size() > MOST_SIZE ? new Unknown("too large") : expression;
    }
}
