package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.lang.reflect.Array;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// What a run by reflection takes and gives: arguments converted to the types a method takes, the object behind a
// Spring proxy, an array as a list, and what a run threw
public final class Reflected {

    private static final int MOST_PROXIES = 4;

    private Reflected() {
    }

    static Object converted(final Object v, final Class<?> t) {
        if (isText(t) && !(v instanceof CharSequence)) {
            return String.valueOf(v);
        }
        if (isLong(t)) {
            return asLong(v);
        }
        return isInt(t) ? asInt(v) : v;
    }

    private static Object asLong(final Object v) {
        if (v instanceof Number) {
            return ((Number) v).longValue();
        }
        return v instanceof String ? Long.valueOf((String) v) : v;
    }

    private static Object asInt(final Object v) {
        if (v instanceof Number) {
            return ((Number) v).intValue();
        }
        return v instanceof String ? Integer.valueOf((String) v) : v;
    }

    public static Object target(final Object given) {
        Object o = given;
        for (int k = 0; k < MOST_PROXIES && o != null; k++) {
            final Class<?> advised = advised(o);
            if (advised == null) {
                return o;
            }
            try {
                final Object source = advised.getMethod("getTargetSource").invoke(o);
                o = source.getClass().getMethod("getTarget").invoke(source);
            } catch (ReflectiveOperationException e) {
                return o;
            }
        }
        return o;
    }

    public static List<Object> arrayList(final Object array) {
        final List<Object> out = new ArrayList<>();
        for (int i = 0; i < Array.getLength(array); i++) {
            out.add(Array.get(array, i));
        }
        return out;
    }

    public static Object thrown(final Throwable t) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (c instanceof Undecided || c instanceof NullPointerException) {
                return Outcomes.UNKNOWN;
            }
        }
        return new Thrown(t);
    }

    // A default method of the interface a proxy stands for, run on the proxy: the JDK lets a handler do so from 16
    @SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_THROWABLE",
            justification = "Evaluating runs the application's own code, which may throw anything; the solve catches"
                    + " each where it judges a condition")
    static Object invokeDefault(final Object proxy, final Method method, final Object[] args) throws Throwable {
        try {
            return InvocationHandler.class.getMethod("invokeDefault", Object.class, Method.class, Object[].class)
                    .invoke(null, proxy, method, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    private static Class<?> advised(final Object o) {
        return Arrays.stream(o.getClass().getInterfaces())
                .filter(i -> "org.springframework.aop.framework.Advised".equals(i.getName()))
                .findFirst()
                .orElse(null);
    }

    private static boolean isText(final Class<?> t) {
        return t == String.class || t == CharSequence.class;
    }

    private static boolean isLong(final Class<?> t) {
        return t == Long.class || t == long.class;
    }

    private static boolean isInt(final Class<?> t) {
        return t == Integer.class || t == int.class;
    }
}
