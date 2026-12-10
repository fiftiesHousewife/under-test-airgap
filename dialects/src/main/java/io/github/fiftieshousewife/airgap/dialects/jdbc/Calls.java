package io.github.fiftieshousewife.airgap.dialects.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Calls on the application's JDBC objects, by reflection, since this code is the bootstrap class loader's and can't
 * name JDBC's types: each method as a public interface declares it, since a driver's own class may not be public, and
 * what the call throws thrown as it is.
 */
@SuppressFBWarnings(value = {"THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION", "BC_UNCONFIRMED_CAST_OF_RETURN_VALUE"},
        justification = "What a JDBC method throws is thrown as it is, whatever it is")
public final class Calls {

    private static final int SCROLL_INSENSITIVE = 1004;
    private static final int READ_ONLY = 1007;
    private static final Map<List<Object>, Method> PUBLIC_METHODS = new ConcurrentHashMap<>();

    private Calls() {
    }

    /**
     * @param method the method to call by reflection
     * @param on the object it is called on, or {@code null} for a static method
     * @param arguments the arguments to pass, or {@code null} for none
     * @return what it returns
     * @throws Exception what it throws, unwrapped from reflection's {@code InvocationTargetException}
     */
    public static Object called(final Method method, final Object on, final Object[] arguments) throws Exception {
        try {
            return method.invoke(on, arguments);
        } catch (InvocationTargetException thrown) {
            throw thrown.getCause() instanceof Exception ? (Exception) thrown.getCause() : thrown;
        }
    }

    /**
     * Makes a statement whose results can be scrolled back, as a database whose driver reads every result whole
     * allows: {@code createStatement()} or {@code prepareStatement(sql)} with scroll-insensitive, read-only results.
     *
     * @param connection the JDBC connection the statement is made on
     * @param method {@code createStatement} or {@code prepareStatement}
     * @param arguments the method's arguments: none, or the SQL
     * @return the statement
     * @throws Exception what the connection throws
     */
    public static Object scrollable(final Object connection, final String method, final Object[] arguments)
            throws Exception {
        final Object[] given = arguments == null ? new Object[0] : arguments;
        final Object[] scrolled = Arrays.copyOf(given, given.length + 2);
        scrolled[scrolled.length - 2] = SCROLL_INSENSITIVE;
        scrolled[scrolled.length - 1] = READ_ONLY;
        return call(connection, method, scrolled);
    }

    // Calls the method of that name taking the arguments' types, where an Integer is an int; for JDBC's own methods
    // that take strings and ints
    static Object call(final Object on, final String name, final Object... arguments) throws Exception {
        final Class<?>[] types = new Class<?>[arguments.length];
        for (int each = 0; each < arguments.length; each++) {
            types[each] = arguments[each] instanceof Integer ? int.class : arguments[each].getClass();
        }
        return called(found(on.getClass(), name, types), on, arguments);
    }

    // The public method, found once for each class, name and argument types: finding it costs more than the call
    private static Method found(final Class<?> type, final String name, final Class<?>[] types)
            throws NoSuchMethodException {
        final List<Object> key = Arrays.asList(type, name, Arrays.asList(types));
        final Method known = PUBLIC_METHODS.get(key);
        if (known != null) {
            return known;
        }
        final Method method = publicMethod(type, name, types);
        PUBLIC_METHODS.put(key, method);
        return method;
    }

    private static Method publicMethod(final Class<?> type, final String name, final Class<?>[] types)
            throws NoSuchMethodException {
        for (final Class<?> each : type.getInterfaces()) {
            try {
                return each.getMethod(name, types);
            } catch (NoSuchMethodException notHere) {
                // Not on this interface: the next one is tried
            }
        }
        return type.getSuperclass() == null ? type.getMethod(name, types)
                : publicMethod(type.getSuperclass(), name, types);
    }

    // A plain createStatement() or prepareStatement(sql), where the dialect's results can always be scrolled back
    static boolean scrolls(final boolean scrollingResults, final Method method) {
        return scrollingResults && (isPlainCreate(method) || isPlainPrepare(method));
    }

    static boolean isPlainCreate(final Method method) {
        return "createStatement".equals(method.getName()) && method.getParameterCount() == 0;
    }

    static boolean isPlainPrepare(final Method method) {
        return "prepareStatement".equals(method.getName()) && method.getParameterCount() == 1;
    }

    static boolean makesStatements(final Method method) {
        return method.getName().startsWith("createStatement") || method.getName().startsWith("prepare");
    }

    static Object[] with(final Object[] arguments, final String sql) {
        final Object[] changed = Arrays.copyOf(arguments, arguments.length);
        changed[0] = sql;
        return changed;
    }

    // What a statement that did nothing answers: no result set, no rows
    static Object nothing(final Method method) {
        final Class<?> answer = method.getReturnType();
        if (answer == boolean.class) {
            return false;
        }
        if (answer == int.class) {
            return 0;
        }
        return answer == long.class ? 0L : null;
    }

    // A statement whose every call does nothing: what one a skip finds is, prepared
    static Object doingNothing(final ClassLoader loader, final Class<?> type) {
        return Proxy.newProxyInstance(loader, new Class<?>[] {type}, (proxy, method, arguments) -> nothing(method));
    }
}
