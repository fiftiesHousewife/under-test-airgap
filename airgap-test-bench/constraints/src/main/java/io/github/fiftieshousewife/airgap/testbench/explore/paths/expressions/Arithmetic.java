package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.Locale;
import lombok.Value;

/**
 * Arithmetic on one or two values, by the operator's name: {@code +}, {@code compare}, an array's {@code length}
 * (with no right side), or an array's item, {@code []}.
 */
@Value
public class Arithmetic implements Expression {

    String operator;
    Expression left;
    Expression right;

    @Override
    public int size() {
        return 1 + left.size() + (right == null ? 0 : right.size());
    }

    @Override
    public Expression with(final Substitution actual) {
        return new Arithmetic(operator, left.with(actual), right == null ? null : right.with(actual));
    }

    @Override
    public String toString() {
        return right == null ? String.format(Locale.ROOT, "%s.%s", left, operator)
                : String.format(Locale.ROOT, "(%s %s %s)", left, operator, right);
    }
}
