package io.github.fiftieshousewife.airgap.dialects.jdbc;

import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.util.ArrayList;
import java.util.List;

// What the stand-in database itself says, and statements run on it past the rules: whether a table has rows, and the
// rows a query of its catalog answers. Through the stand-in's own connection, by reflection.
final class Lookups implements Database {

    private final Object connection;

    Lookups(final Object connection) {
        this.connection = connection;
    }

    // Whether the table has no rows; false if it can't be read, so a statement on it runs and says why itself. Asked
    // on the application's own session, so rows its open transaction wrote count; and with FETCH FIRST, which H2
    // reads in every mode, where LIMIT is refused in its Oracle and SQL Server modes
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // JDBC by reflection declares Exception
    boolean isEmpty(final String table) {
        try {
            final Object statement = Calls.call(connection, "createStatement");
            try {
                final Object rows = Calls.call(statement, "executeQuery",
                        Sql.of("SELECT 1 FROM {} FETCH FIRST 1 ROW ONLY", Sql.reference(table)).toString());
                return !(Boolean) Calls.call(rows, "next");
            } finally {
                Calls.call(statement, "close");
            }
        } catch (Exception unreadable) {
            return false;
        }
    }

    // Each row a query answers, its first columns as text, the query given its text parameters in order
    @Override
    public List<String[]> rows(final Sql sql, final int columns, final String... parameters) throws Exception {
        final Object statement = Calls.call(connection, "prepareStatement", sql.toString());
        for (int each = 0; each < parameters.length; each++) {
            Calls.call(statement, "setString", each + 1, parameters[each]);
        }
        final Object answer = Calls.call(statement, "executeQuery");
        final List<String[]> rows = new ArrayList<>();
        while ((Boolean) Calls.call(answer, "next")) {
            final String[] row = new String[columns];
            for (int column = 0; column < columns; column++) {
                row[column] = (String) Calls.call(answer, "getString", column + 1);
            }
            rows.add(row);
        }
        return rows;
    }

    // Runs a statement on the stand-in itself, past the rules
    @Override
    public void run(final Sql sql) throws Exception {
        Calls.call(Calls.call(connection, "createStatement"), "execute", sql.toString());
    }
}
