package io.github.fiftieshousewife.airgap.testbench.explore.paths.expressions;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import lombok.EqualsAndHashCode;
import lombok.Value;

/**
 * A comparison that holds on one side of a branch: {@code ==}, {@code !=}, {@code <}, {@code >=}, {@code >} or
 * {@code <=} between two expressions, or {@code in} or {@code not in} a switch's cases, held as a constant list; or
 * {@code is not} a kind of JSON value, {@code "object"}, {@code "array"} or {@code "number"}, held as a constant.
 */
@Value
@EqualsAndHashCode(cacheStrategy = EqualsAndHashCode.CacheStrategy.LAZY)
public class Condition {

    String operator;
    Expression left;
    Expression right;

    /**
     * @param conditions conditions in a called method's terms
     * @param actual the value each of its parameters has where it is called
     * @return the same conditions in the caller's terms
     */
    public static List<Condition> with(final List<Condition> conditions,
            final Substitution actual) {
        return conditions.stream().map(condition -> new Condition(condition.operator, condition.left.with(actual),
                condition.right.with(actual))).collect(Collectors.toList());
    }

    /** @return whether a parameter is part of either side */
    public boolean readsParameters() {
        return left.readsParameters() || right != null && right.readsParameters();
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "%s %s %s", left, operator, right);
    }
}
