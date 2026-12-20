package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Constants;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.IntPredicate;

// Two values compared as the application's code would: numbers by value, a boolean as 1 or 0, a character as its
// code
public final class Comparing {

    private static final Map<String, IntPredicate> ORDERS = ordersByOperator();

    private Comparing() {
    }

    public static Object compare(final String op, final Object a, final Object b) {
        if (a instanceof Thrown || b instanceof Thrown) {
            return Outcomes.UNKNOWN;
        }
        if ("==".equals(op) || "!=".equals(op)) {
            return "==".equals(op) == isEqual(a, b);
        }
        return ordered(ORDERS.get(op), norm(a), norm(b));
    }

    private static Object ordered(final IntPredicate order, final Object x, final Object y) {
        if (order == null || !(x instanceof Number) || !(y instanceof Number)) {
            return Outcomes.UNKNOWN;
        }
        return order.test(Double.compare(((Number) x).doubleValue(), ((Number) y).doubleValue()));
    }

    private static boolean isEqual(final Object a, final Object b) {
        return Objects.equals(norm(a), norm(b)) || Constants.isSameNumber(a, b);
    }

    private static Map<String, IntPredicate> ordersByOperator() {
        final Map<String, IntPredicate> m = new HashMap<>();
        m.put("<", cmp -> cmp < 0);
        m.put(">=", cmp -> cmp >= 0);
        m.put(">", cmp -> cmp > 0);
        m.put("<=", cmp -> cmp <= 0);
        return m;
    }

    public static boolean sameValue(final Object a, final Object b) {
        final Object x = norm(a);
        final Object y = norm(b);
        if (x instanceof Number && y instanceof Number) {
            try {
                return new BigDecimal(x.toString()).compareTo(new BigDecimal(y.toString())) == 0;
            } catch (NumberFormatException notDecimal) {
                return x.equals(y);
            }
        }
        return Objects.equals(x, y);
    }

    public static Object norm(final Object v) {
        if (v instanceof Boolean) {
            return (Boolean) v ? 1 : 0;
        }
        if (v instanceof Character) {
            return (int) (Character) v;
        }
        return v;
    }
}
