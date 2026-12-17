package io.github.fiftieshousewife.airgap.dialects.data;

import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.dialects.sql.SqlFile;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * One stand-in database's rows, kept beside it in a schema of airgap's, AIRGAP_BASELINE unless named: a copy of each
 * table but H2's catalogs (PostgreSQL mode's PG_CATALOG among them, which H2 lists but can't write) and airgap's own
 * schemas, named AIRGAP_ and more; with what H2 says of each table's last change and each identity's and sequence's
 * next value. A revert puts back only the tables that changed since, foreign keys unchecked meanwhile so no delete
 * cascades, then restarts their identities and the sequences that moved; a copy kept for a stage of a run leaves them
 * to go on, so a row made after a revert takes a key no row made before it holds. H2's own commands and catalog,
 * beneath the dialect, the same in every mode.
 */
public final class Baseline {

    private static final String SCHEMA = "AIRGAP_BASELINE";

    private final String schema;
    private final boolean restarts;
    private final Map<List<String>, String> changes;
    private final Map<List<String>, String> sequences;
    private final List<String[]> identities;

    private Baseline(final Database database, final String schema, final boolean restarts) throws Exception {
        this.schema = schema;
        this.restarts = restarts;
        this.changes = tables(database);
        this.sequences = named(database.rows(SqlFile.of("baseline-sequences"), 3));
        this.identities = database.rows(SqlFile.of("baseline-identities"), 4);
    }

    /** @param database the database, beneath the dialect @return its rows, kept @throws Exception from H2 */
    public static Baseline keep(final Database database) throws Exception {
        copy(database, SCHEMA);
        return new Baseline(database, SCHEMA, true);
    }

    /**
     * @param database the database, opened beneath the dialect
     * @param schema the schema it is kept in, starting AIRGAP_, replacing what it held
     * @return its rows, kept; a revert to them leaves identity columns and sequences to go on
     * @throws Exception what H2 throws
     */
    public static Baseline keepIn(final Database database, final String schema) throws Exception {
        copy(database, schema);
        return new Baseline(database, schema, false);
    }

    // Copies each table's rows into the schema
    private static void copy(final Database database, final String schema) throws Exception {
        database.run(Sql.of("DROP SCHEMA IF EXISTS {} CASCADE", Sql.plain(schema)));
        database.run(Sql.of("CREATE SCHEMA {}", Sql.plain(schema)));
        for (final List<String> table : tables(database).keySet()) {
            database.run(Sql.of("CREATE TABLE {} AS SELECT * FROM {}", copyOf(schema, table), name(table)));
        }
    }

    /** @param database beneath the dialect @return the tables changed since kept or reverted @throws Exception H2's */
    public List<List<String>> changedSince(final Database database) throws Exception {
        final Map<List<String>, String> now = tables(database);
        return now.keySet().stream().filter(table -> !now.get(table).equals(changes.get(table)))
                .collect(Collectors.toList());
    }

    /** @param table a table, as its schema and name @return its copy, kept here */
    public Sql copyOf(final List<String> table) {
        return copyOf(schema, table);
    }

    /**
     * @param database the database, opened beneath the dialect
     * @return false, having changed nothing, where a table was made or dropped since: only the whole copy can put
     *     that back
     * @throws Exception what H2 throws
     */
    public boolean revert(final Database database) throws Exception {
        if (!tables(database).keySet().equals(changes.keySet())) {
            return false;
        }
        final List<List<String>> changed = changedSince(database);
        database.run(Sql.of("SET REFERENTIAL_INTEGRITY FALSE"));
        try {
            putBack(database, changed);
        } finally {
            database.run(Sql.of("SET REFERENTIAL_INTEGRITY TRUE"));
        }
        changes.putAll(tables(database));
        return true;
    }

    private void putBack(final Database database, final List<List<String>> changed) throws Exception {
        for (final List<String> table : changed) {
            database.run(Sql.of("DELETE FROM {}", name(table)));
            database.run(Sql.of("INSERT INTO {} OVERRIDING SYSTEM VALUE SELECT * FROM {}", name(table), copyOf(table)));
        }
        if (restarts) {
            restartIdentities(database, changed);
            restartSequences(database);
        }
    }

    private void restartIdentities(final Database database, final List<List<String>> changed) throws Exception {
        for (final String[] identity : identities) {
            final List<String> table = Arrays.asList(identity[0], identity[1]);
            if (changed.contains(table)) {
                database.run(Sql.of("ALTER TABLE {} ALTER COLUMN {} RESTART WITH {}", name(table),
                        Sql.name(identity[2]), Sql.number(Long.parseLong(identity[3]))));
            }
        }
    }

    private void restartSequences(final Database database) throws Exception {
        final Map<List<String>, String> held = named(database.rows(SqlFile.of("baseline-sequences"), 3));
        for (final Map.Entry<List<String>, String> now : held.entrySet()) {
            final String kept = sequences.get(now.getKey());
            if (kept != null && !kept.equals(now.getValue())) {
                database.run(Sql.of("ALTER SEQUENCE {} RESTART WITH {}", name(now.getKey()),
                        Sql.number(Long.parseLong(kept))));
            }
        }
    }

    // Each row's first two columns, its schema and name, and its third
    private static Map<List<String>, String> named(final List<String[]> rows) {
        final Map<List<String>, String> named = new LinkedHashMap<>();
        rows.forEach(row -> named.put(Arrays.asList(row[0], row[1]), String.valueOf(row[2])));
        return named;
    }

    // What H2 says of each table's last change, by its schema and name
    private static Map<List<String>, String> tables(final Database database) throws Exception {
        return named(database.rows(SqlFile.of("baseline-tables"), 3));
    }

    // The copy of a table in the schema, named for its schema and name
    private static Sql copyOf(final String schema, final List<String> table) {
        return Sql.of("{}.{}", Sql.plain(schema), Sql.name(table.get(0) + "." + table.get(1)));
    }

    private static Sql name(final List<String> table) {
        return Sql.name(table.get(0), table.get(1));
    }
}
