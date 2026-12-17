package io.github.fiftieshousewife.airgap.testbench.explore.sqlrows;

import io.github.fiftieshousewife.airgap.dialects.data.Baseline;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// The rows each endpoint that succeeded from a stage added or changed, kept in a schema of its own, and H2's script of
// each table it created; added to the stage's rows, with checks of foreign keys off, to make the next stage's
final class SuccessRows {

    private final ConnectionDatabase database;
    private final Map<String, List<List<String>>> kept = new HashMap<>();
    private final Map<String, List<String>> created = new HashMap<>();

    SuccessRows(final ConnectionDatabase database) {
        this.database = database;
    }

    // Keeps the rows each table the endpoint changed holds and the stage's copy of it doesn't; for a table the copy
    // lacks, which the endpoint created, H2's script of the table
    void keep(final String endpoint, final Baseline baseline, final List<String> copied) throws SQLException {
        final String schema = StageCopies.schema("AIRGAP_KEPT_", endpoint);
        database.run(Sql.of("DROP SCHEMA IF EXISTS {} CASCADE", Sql.plain(schema)));
        database.run(Sql.of("CREATE SCHEMA {}", Sql.plain(schema)));
        final List<List<String>> tables = new ArrayList<>();
        final List<String> script = new ArrayList<>();
        for (final List<String> table : StageCopies.fromH2(() -> baseline.changedSince(database))) {
            if (copied.contains(String.join(".", table))) {
                database.run(Sql.of("CREATE TABLE {} AS SELECT * FROM {} EXCEPT SELECT * FROM {}",
                        keptCopy(schema, table), Sql.name(table.get(0), table.get(1)), baseline.copyOf(table)));
                tables.add(table);
            } else {
                database.rows(Sql.of("SCRIPT TABLE {}", Sql.name(table.get(0), table.get(1))), 1)
                        .forEach(row -> script.add(row[0]));
            }
        }
        kept.put(endpoint, tables);
        created.put(endpoint, script);
    }

    // Adds the rows the endpoint's success kept, a row it changed replacing the row it was; false if a row clashed
    List<String> add(final String endpoint) throws SQLException {
        final String schema = StageCopies.schema("AIRGAP_KEPT_", endpoint);
        final List<String> clashes = new ArrayList<>();
        database.run(Sql.of("SET REFERENTIAL_INTEGRITY FALSE"));
        try {
            madeAgain(endpoint, clashes);
            for (final List<String> table : kept.getOrDefault(endpoint, new ArrayList<>())) {
                added(Sql.name(table.get(0), table.get(1)), keptCopy(schema, table), clashes);
            }
            return clashes;
        } finally {
            database.run(Sql.of("SET REFERENTIAL_INTEGRITY TRUE"));
        }
    }

    // Creates again each table the endpoint created, with its rows, from H2's script of it; each statement H2
    // rejected is listed
    private void madeAgain(final String endpoint, final List<String> clashes) {
        for (final String statement : created.getOrDefault(endpoint, new ArrayList<>())) {
            try {
                database.run(Sql.scripted(statement));
            } catch (SQLException unmade) {
                clashes.add(firstLine(unmade));
            }
        }
    }

    // Merges the kept rows by the table's primary key, or, for a table with none, inserts them; H2's message listed
    // if neither could
    private void added(final Sql table, final Sql rows, final List<String> clashes) {
        try {
            database.run(Sql.of("MERGE INTO {} SELECT * FROM {}", table, rows));
        } catch (SQLException unmerged) {
            try {
                database.run(Sql.of("INSERT INTO {} OVERRIDING SYSTEM VALUE SELECT * FROM {}", table, rows));
            } catch (SQLException clashed) {
                clashes.add(firstLine(clashed));
            }
        }
    }

    private static String firstLine(final SQLException rejected) {
        return String.valueOf(rejected.getMessage()).split("\\R", 2)[0];
    }

    void forget() {
        kept.clear();
        created.clear();
    }

    private static Sql keptCopy(final String schema, final List<String> table) {
        return Sql.of("{}.{}", Sql.plain(schema), Sql.name(String.join(".", table)));
    }
}
