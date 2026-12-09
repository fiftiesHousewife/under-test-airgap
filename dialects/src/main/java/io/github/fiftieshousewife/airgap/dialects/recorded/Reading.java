package io.github.fiftieshousewife.airgap.dialects.recorded;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * One result set an application reads from a stand-in, counted as it is read: each row it moves to, and the first
 * {@value #MOST_VALUES} values it reads, each by its table and column. Told once, as a {@link ResultRead}, when a move
 * finds no more rows, or the result set or its statement is closed, whichever comes first. Its calls are made by
 * reflection, since this code can't name JDBC's types.
 */
public final class Reading {

    public static final int MOST_VALUES = 200;

    private final Object results;
    private final ResultRead about;
    private final Consumer<ResultRead> told;
    private final List<ReadValue> values = new ArrayList<>();
    private final Map<Object, String> columns = new HashMap<>();
    private int rows;
    private boolean ended;

    /**
     * @param results the result set as the database gave it
     * @param about the SQL it came from and the method that gave it
     * @param told what is told when it ends, or null to read nothing
     */
    public Reading(final Object results, final ResultRead about, final Consumer<ResultRead> told) {
        this.results = results;
        this.about = about;
        this.told = told;
    }

    /**
     * @param results a result set as the database gave it
     * @return a reading of it that reads and tells nothing
     */
    public static Reading unread(final Object results) {
        return new Reading(results, null, null);
    }

    /** @return the result set as the database gave it */
    public Object getResults() {
        return results;
    }

    /**
     * @param method the name of the method the application called on the result set
     * @param arguments the column it read, by position or label, for a getter
     * @param answer what the result set gave
     * @return the answer, as it was
     */
    public Object after(final String method, final Object[] arguments, final Object answer) {
        if (told == null) {
            return answer;
        }
        if ("next".equals(method)) {
            moved(Boolean.TRUE.equals(answer));
        } else if ("close".equals(method)) {
            end(false);
        } else if (isValueRead(method, arguments)) {
            values.add(new ReadValue(columnOf(arguments[0]), Texts.typeOf(answer), Texts.of(answer)));
        }
        return answer;
    }

    /** Ends the reading, if it was still open, as a result set closed with its statement. */
    public void closed() {
        if (told != null) {
            end(false);
        }
    }

    private void moved(final boolean found) {
        if (found) {
            rows++;
        } else {
            end(true);
        }
    }

    private boolean isValueRead(final String method, final Object[] arguments) {
        return method.startsWith("get") && values.size() < MOST_VALUES && isColumn(arguments);
    }

    private static boolean isColumn(final Object[] arguments) {
        return arguments != null && arguments.length > 0
                && (arguments[0] instanceof Integer || arguments[0] instanceof String);
    }

    private void end(final boolean whole) {
        if (!ended) {
            ended = true;
            told.accept(about.toBuilder().rows(rows).whole(whole).values(values).build());
        }
    }

    // A column, given by its position or its label, as table.column where the database names its table
    private String columnOf(final Object given) {
        return columns.computeIfAbsent(given, this::named);
    }

    private String named(final Object given) {
        try {
            final Object metadata = call(results, "java.sql.ResultSet.getMetaData", null);
            final int position = given instanceof Integer ? (Integer) given
                    : (Integer) call(results, "java.sql.ResultSet.findColumn", given);
            final String table = (String) call(metadata, "java.sql.ResultSetMetaData.getTableName", position);
            final String label = (String) call(metadata, "java.sql.ResultSetMetaData.getColumnLabel", position);
            return table == null || table.isEmpty() ? label : table + "." + label;
        } catch (ReflectiveOperationException unread) {
            return String.valueOf(given);
        }
    }

    // A JDBC method, named with its interface, called with one argument, a position or a label, or none if null
    private static Object call(final Object on, final String method, final Object argument)
            throws ReflectiveOperationException {
        final Method called = methodOf(on, method, argument);
        try {
            return argument == null ? called.invoke(on) : called.invoke(on, argument);
        } catch (InvocationTargetException thrown) {
            throw new ReflectiveOperationException(thrown.getCause());
        }
    }

    private static Method methodOf(final Object on, final String method, final Object argument)
            throws ReflectiveOperationException {
        final ClassLoader loader = on.getClass().getClassLoader();
        final Class<?> declaring = Class.forName(method.substring(0, method.lastIndexOf('.')), false,
                loader == null ? ClassLoader.getSystemClassLoader() : loader);
        final String name = method.substring(method.lastIndexOf('.') + 1);
        return argument == null ? declaring.getMethod(name)
                : declaring.getMethod(name, argument instanceof Integer ? int.class : String.class);
    }
}
