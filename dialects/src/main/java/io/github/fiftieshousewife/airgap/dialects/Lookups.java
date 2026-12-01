package io.github.fiftieshousewife.airgap.dialects;

import java.util.Locale;

// What the stand-in database itself says: whether a table has rows, and H2's name for a constraint. Through the
// stand-in's own connection, by reflection.
final class Lookups {

    private final Object connection;

    Lookups(final Object connection) {
        this.connection = connection;
    }

    // Whether the table has no rows; false if it can't be read, so a statement on it runs and says why itself
    boolean isEmpty(final String table) {
        try {
            final Object statement = Calls.call(connection, "createStatement", new Class<?>[0]);
            final Object rows = Calls.call(statement, "executeQuery", new Class<?>[] {String.class},
                    "SELECT 1 FROM " + table + " LIMIT 1");
            return !(Boolean) Calls.call(rows, "next", new Class<?>[0]);
        } catch (Exception unreadable) {
            return false;
        }
    }

    // H2's name for the table's constraint of the type on the column, or null if it has none
    String constraintName(final String table, final String column, final String type) throws Exception {
        final Object statement = Calls.call(connection, "prepareStatement", new Class<?>[] {String.class},
                "SELECT c.CONSTRAINT_NAME FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS c"
                        + " JOIN INFORMATION_SCHEMA.KEY_COLUMN_USAGE k ON k.CONSTRAINT_NAME = c.CONSTRAINT_NAME"
                        + " AND k.TABLE_NAME = c.TABLE_NAME WHERE LOWER(c.TABLE_NAME) = ? AND c.CONSTRAINT_TYPE = ?"
                        + " AND LOWER(k.COLUMN_NAME) = ?");
        set(statement, 1, table.toLowerCase(Locale.ROOT));
        set(statement, 2, type);
        set(statement, 3, column.toLowerCase(Locale.ROOT));
        final Object rows = Calls.call(statement, "executeQuery", new Class<?>[0]);
        return (Boolean) Calls.call(rows, "next", new Class<?>[0])
                ? (String) Calls.call(rows, "getString", new Class<?>[] {int.class}, 1) : null;
    }

    private static void set(final Object statement, final int index, final String value) throws Exception {
        Calls.call(statement, "setString", new Class<?>[] {int.class, String.class}, index, value);
    }
}
