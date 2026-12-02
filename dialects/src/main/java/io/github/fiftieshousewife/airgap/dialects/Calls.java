package io.github.fiftieshousewife.airgap.dialects;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Calls on the application's JDBC objects, by reflection, since this code is the bootstrap class loader's and can't
 * name JDBC's types: each method as a public interface declares it, since a driver's own class may not be public, and
 * what the call throws thrown as it is.
 */
@SuppressFBWarnings(value = {"THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION", "BC_UNCONFIRMED_CAST_OF_RETURN_VALUE"},
        justification = "What a JDBC method throws is thrown as it is, whatever it is")
public final class Calls {

    private Calls() {
    }

    /**
     * @param method the method
     * @param on the object called
     * @param arguments its arguments
     * @return what it returns
     * @throws Exception what it throws
     */
    public static Object called(final Method method, final Object on, final Object[] arguments) throws Exception {
        try {
            return method.invoke(on, arguments);
        } catch (InvocationTargetException thrown) {
            throw thrown.getCause() instanceof Exception ? (Exception) thrown.getCause() : thrown;
        }
    }

    // Calls the method of that name taking the arguments' types, where an Integer is an int; for JDBC's own methods
    // that take strings and ints
    static Object call(final Object on, final String name, final Object... arguments) throws Exception {
        final Class<?>[] types = new Class<?>[arguments.length];
        for (int each = 0; each < arguments.length; each++) {
            types[each] = arguments[each] instanceof Integer ? int.class : arguments[each].getClass();
        }
        return called(publicMethod(on.getClass(), name, types), on, arguments);
    }

    private static Method publicMethod(final Class<?> type, final String name, final Class<?>[] types)
            throws NoSuchMethodException {
        for (final Class<?> each : type.getInterfaces()) {
            try {
                return each.getMethod(name, types);
            } catch (NoSuchMethodException notHere) {
                notHere.getClass();
            }
        }
        return type.getSuperclass() == null ? type.getMethod(name, types)
                : publicMethod(type.getSuperclass(), name, types);
    }
}
