package io.github.fiftieshousewife.airgap.dialects.data;

import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.dialects.sql.SqlFile;
import java.util.List;
import java.util.stream.Collectors;

// A table's identity columns: the next value H2 holds for each, written at the end of a state's ranges as #57, and
// each restarted when a state is loaded, at the value met if the state holds one, so the application's next create
// takes the id it took while the explorer ran, though an insert that failed then used one up; else past the highest
// id loaded. And each sequence moved past the highest id loaded, by its increment, if it isn't already: an application
// whose ids come from a sequence, as Hibernate's do, would otherwise hand out the ids of the rows the state loaded, and
// Hibernate's pooled ids are the block of an increment below the value it reads. With H2's own commands, beneath the
// dialect
final class IdentityColumns {

    private final Database database;
    private final Sql qualified;
    private final List<String[]> identities;

    // columns: each as TableCsv reads it, schema, table, column, type and whether it is an identity
    IdentityColumns(final Database database, final Sql qualified, final List<String[]> columns) {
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
        final List<String[]> next = database.rows(SqlFile.of("identity-columns-next"), 1, column[0], column[1],
                column[2]);
        final String first = next.isEmpty() ? null : next.get(0)[0];
        return first == null ? "" : Ranges.NEXT_ID + first;
    }

    // met: the next value the state held, 0 if none
    void restart(final long met) throws Exception {
        for (final String[] column : identities) {
            final Sql name = Sql.name(column[2]);
            final long pastLoaded = Long.parseLong(database.rows(Sql.of("SELECT COALESCE(MAX({}), 0) + 1 FROM {}", name,
                    qualified), 1).get(0)[0]);
            database.run(Sql.of("ALTER TABLE {} ALTER COLUMN {} RESTART WITH {}", qualified, name,
                    Sql.number(Math.max(met, pastLoaded))));
        }
    }

    // schema and table: the table's, as H2 holds them
    void sequencesPastLoaded(final String schema, final String table) throws Exception {
        long highest = 0;
        for (final String[] key : database.rows(SqlFile.of("primary-key-columns"), 1, schema, table)) {
            highest = Math.max(highest, highestNumber(Sql.name(key[0])));
        }
        for (final String[] sequence : database.rows(SqlFile.of("sequences-next"), 4)) {
            final long increment = Long.parseLong(sequence[3]);
            if (reaches(Long.parseLong(sequence[2]), increment, highest)) {
                database.run(Sql.of("ALTER SEQUENCE {} RESTART WITH {}", Sql.name(sequence[0], sequence[1]),
                        Sql.number(highest + increment)));
            }
        }
    }

    // Whether the lowest id of the block the sequence's next value gives, an increment wide, is one loaded or below
    private static boolean reaches(final long next, final long increment, final long highest) {
        return highest > 0 && increment > 0 && next - increment < highest;
    }

    // The highest value of the column if it holds numbers, else 0
    private long highestNumber(final Sql column) throws Exception {
        final String highest = database.rows(Sql.of("SELECT CAST(MAX({}) AS VARCHAR) FROM {}", column, qualified), 1)
                .get(0)[0];
        try {
            return highest == null ? 0 : Long.parseLong(highest);
        } catch (NumberFormatException notANumber) {
            return 0;
        }
    }
}
