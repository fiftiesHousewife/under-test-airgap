package io.github.fiftieshousewife.airgap.agent.jdbc;

import io.github.fiftieshousewife.airgap.agent.Gate;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Which statement's results each column is read from: every prepared statement, and every result set, is noted
 * against the shape of the statement it came from, as it is made; each column the application then reads from a
 * result set by its name ({@code getString("author")}) is recorded against that shape, with the getter it was read by,
 * never the value. Noted weakly, so nothing is kept alive by it. Loaded by the bootstrap class loader, like
 * {@link Gate}.
 */
public final class SqlResults {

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
     * @param statement the statement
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
     * @param results the result set
     * @param column the column's name, as the application wrote it
     * @param getter the method it is read by
     */
    public static void read(final Object results, final String column, final String getter) {
        final SqlFile into = SqlRecord.recording();
        if (into == null || column == null || Gate.isDeciding()) {
            return;
        }
        final String shape = SHAPES.get(results);
        if (shape == null) {
            return;
        }
        Gate.decidingStarts();
        try {
            into.column(shape, column, getter);
        } finally {
            Gate.decidingEnds();
        }
    }
}
