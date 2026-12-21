package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Made;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * A condition decided by its constants alone, before any body is tried. A term evaluates to its constant, to
 * {@link #SOME_OBJECT} if it is an object being made, which is never null, or else to {@link #NOT_CONSTANT}.
 */
public final class Constants {

    public static final Object NOT_CONSTANT = new Object();
    public static final Object SOME_OBJECT = new Object();
    private static final List<String> ORDERINGS = Arrays.asList("<", "<=", ">", ">=");

    private Constants() {
    }

    /**
     * @return the object it makes, if it is one being made
     */
    public static Made madeBy(final Term e) {
        if (e instanceof Made) {
            return (Made) e;
        }
        return e instanceof CallTo && "<init>".equals(((CallTo) e).getName())
                        && ((CallTo) e).getReceiver() instanceof Made
                ? (Made) ((CallTo) e).getReceiver()
                : null;
    }

    /**
     * @return whether it holds, if its two sides are constants; otherwise null
     */
    public static Boolean constant(final Condition c) {
        return c.getRight() == null ? null
                : holds(c.getOperator(), constantValue(c.getLeft()), constantValue(c.getRight()));
    }

    /**
     * @param x a constant, {@link #SOME_OBJECT} or {@link #NOT_CONSTANT}, as {@link #constantValue} reads a term
     * @param y the same, for the right side
     * @return whether the comparison holds, where both sides are known and the operator compares; otherwise null
     */
    @SuppressFBWarnings(value = "NP_BOOLEAN_RETURN_NULL",
            justification = "Null is the third answer, not known, which each caller checks")
    public static Boolean holds(final String operator, final Object x, final Object y) {
        if (x == NOT_CONSTANT || y == NOT_CONSTANT || !isComparison(operator)) {
            return null;
        }
        return isEquality(operator) ? equality(operator, x, y) : ordering(operator, x, y);
    }

    /**
     * @return its constant, {@link #SOME_OBJECT} for an object being made, or {@link #NOT_CONSTANT}
     */
    public static Object constantValue(final Term e) {
        if (e instanceof Const) {
            final Object v = ((Const) e).getValue();
            return "float-const".equals(v) ? NOT_CONSTANT : v;
        }
        return madeBy(e) != null ? SOME_OBJECT : NOT_CONSTANT;
    }

    private static boolean isComparison(final String operator) {
        return isEquality(operator) || ORDERINGS.contains(operator);
    }

    private static boolean isEquality(final String operator) {
        return "==".equals(operator) || "!=".equals(operator);
    }

    /** @return whether both are numbers of the same value, of whatever types, zero and minus zero the same */
    public static boolean isSameNumber(final Object x, final Object y) {
        return x instanceof Number && y instanceof Number
                && Double.compare(((Number) x).doubleValue() + 0.0, ((Number) y).doubleValue() + 0.0) == 0;
    }

    private static Boolean equality(final String operator, final Object x, final Object y) {
        final boolean same = Objects.equals(x, y) || isSameNumber(x, y);
        return "==".equals(operator) == same;
    }

    @SuppressFBWarnings(value = "NP_BOOLEAN_RETURN_NULL",
            justification = "Null is the third answer, not known, which each caller checks")
    private static Boolean ordering(final String operator, final Object x, final Object y) {
        if (!(x instanceof Number) || !(y instanceof Number)) {
            return null;
        }
        return ordered(operator, Double.compare(((Number) x).doubleValue(), ((Number) y).doubleValue()));
    }

    private static boolean ordered(final String operator, final int k) {
        switch (operator) {
            case "<":
                return k < 0;
            case "<=":
                return k <= 0;
            case ">":
                return k > 0;
            default:
                return k >= 0;
        }
    }
}
