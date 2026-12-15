package io.github.fiftieshousewife.airgap.agent.jdbc;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.OwnWork;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;

/**
 * Which statement's results each column is read from: every prepared statement, and every result set, is noted against
 * the shape of the statement it came from, as it is made; each column the application then reads from a result set by
 * its name ({@code getString("author")}) is recorded against that shape, with the getter it was read by, and each
 * placeholder of a prepared statement with the setter its value is bound by ({@code setInt}), never the value. Noted
 * weakly, so nothing is kept alive by it. Loaded by the bootstrap class loader, like {@link Gate}.
 */
public final class SqlResults {

    private static final OwnWork OWN_WORK = Gate.ownWork();
    private static final Map<Object, String> SHAPES = Collections.synchronizedMap(new WeakHashMap<Object, String>());

    private SqlResults() {
    }

    // A statement or result set came from the statement whose shape is given
    static void came(final Object made, final String shape) {
        if (made != null && shape != null && !(made instanceof Number) && !(made instanceof Boolean)) {
            SHAPES.put(made, shape);
        }
    }

    /**
     * A prepared statement ran its query.
     *
     * @param statement the prepared statement, recorded only if the SQL it came from was
     * @param results the result set it answered, or null if it threw
     */
    public static void ranQuery(final Object statement, final Object results) {
        if (results != null && SqlRecord.recording() != null) {
            came(results, SHAPES.get(statement));
        }
    }

    /**
     * A column is being read from a result set by its name.
     *
     * @param results the result set, recorded only if the SQL it came from was
     * @param column the column's name, as the application wrote it
     * @param getter the method it is read by
     */
    public static void read(final Object results, final String column, final String getter) {
        if (column != null) {
            record(results, (into, shape) -> into.column(shape, column, getter));
        }
    }

    /**
     * A value is being bound to one of a prepared statement's placeholders. Only the setter is recorded.
     *
     * @param statement the prepared statement
     * @param position the placeholder's position, from 1
     * @param setter the method it is bound by, such as {@code setInt}
     */
    public static void bound(final Object statement, final int position, final String setter) {
        record(statement, (into, shape) -> into.bound(shape, position, setter));
    }

    /**
     * A placeholder is being set to null.
     *
     * @param statement the prepared statement
     * @param position the placeholder's position, from 1
     * @param sqlType the {@code java.sql.Types} number it is set to null as
     */
    public static void boundNull(final Object statement, final int position, final int sqlType) {
        bound(statement, position, "setNull(" + sqlType + ")");
    }

    /**
     * A value is being bound to a placeholder by {@code setObject}. Only the value's class is recorded.
     *
     * @param statement the prepared statement
     * @param position the placeholder's position, from 1
     * @param value the value, whose class alone is recorded
     */
    public static void boundObject(final Object statement, final int position, final Object value) {
        bound(statement, position, "setObject(" + (value == null ? "null" : value.getClass().getName()) + ")");
    }

    private static void record(final Object from, final BiConsumer<SqlFile, String> line) {
        final SqlFile into = SqlRecord.recording();
        if (into == null || Gate.isDeciding()) {
            return;
        }
        final String shape = SHAPES.get(from);
        if (shape == null) {
            return;
        }
        OWN_WORK.starts();
        try {
            line.accept(into, shape);
        } finally {
            OWN_WORK.ends();
        }
    }
}
