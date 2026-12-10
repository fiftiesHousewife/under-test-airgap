package io.github.fiftieshousewife.airgap.dialects.data;

import java.util.List;
import java.util.stream.Collectors;

// A table's identity columns: the next value H2 holds for each, written at the end of a state's ranges as #57, and
// each restarted when a state is loaded, at the value met if the state holds one, so the application's next create
// takes the id it took while the explorer ran, though an insert that failed then used one up; else past the highest
// id loaded. With H2's own commands, beneath the dialect
final class IdentityColumns {

    private static final String NEXT = "SELECT IDENTITY_BASE FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = ?"
            + " AND TABLE_NAME = ? AND COLUMN_NAME = ?";

    private final Database database;
    private final String qualified;
    private final List<String[]> identities;

    // columns: each as TableCsv reads it, schema, table, column, type and whether it is an identity
    IdentityColumns(final Database database, final String qualified, final List<String[]> columns) {
        this.database = database;
        this.qualified = qualified;
        this.identities = columns.stream().filter(column -> "YES".equals(column[4])).collect(Collectors.toList());
    }

    // The next value of the first identity column, as #57; nothing if the table has none
    String nextId() throws Exception {
        if (identities.isEmpty()) {
            return "";
        }
        final String[] column = identities.get(0);
        final List<String[]> next = database.rows(NEXT, 1, column[0], column[1], column[2]);
        return next.isEmpty() || next.get(0)[0] == null ? "" : Ranges.NEXT_ID + next.get(0)[0];
    }

    // met: the next value the state held, 0 if none
    void restart(final long met) throws Exception {
        for (final String[] column : identities) {
            final String name = '"' + column[2].replace("\"", "\"\"") + '"';
            final long pastLoaded = Long.parseLong(database.rows("SELECT COALESCE(MAX(" + name + "), 0) + 1 FROM "
                    + qualified, 1).get(0)[0]);
            database.run("ALTER TABLE " + qualified + " ALTER COLUMN " + name + " RESTART WITH "
                    + Math.max(met, pastLoaded));
        }
    }
}
