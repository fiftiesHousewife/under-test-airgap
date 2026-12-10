package io.github.fiftieshousewife.airgap.dialects.data;

import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One stand-in database's reference data, kept beside it in the schema AIRGAP_BASELINE: a copy of each table's rows,
 * but for H2's catalogs, PostgreSQL mode's PG_CATALOG among them, whose tables H2 lists as ordinary ones but can't
 * write, and what H2 says of each table's last change and of each identity column's and sequence's next value. Reverted
 * table by table: only the tables H2 says changed since have their rows put back, with the checks of foreign keys off
 * meanwhile, so no delete cascades; then their identity columns and the sequences that moved are restarted. H2's own
 * commands and catalog, which no DSL builds, beneath the dialect, the same in every mode.
 */
public final class Baseline {

    private static final String SCHEMA = "AIRGAP_BASELINE";
    private static final String TABLES = "SELECT TABLE_SCHEMA, TABLE_NAME, LAST_MODIFICATION FROM INFORMATION_SCHEMA"
            + ".TABLES WHERE TABLE_TYPE = 'BASE TABLE' AND UPPER(TABLE_SCHEMA) NOT IN ('INFORMATION_SCHEMA',"
            + " 'PG_CATALOG', ?, 'AIRGAP_DATA')";
    private static final String IDENTITIES = "SELECT TABLE_SCHEMA, TABLE_NAME, COLUMN_NAME, IDENTITY_BASE FROM"
            + " INFORMATION_SCHEMA.COLUMNS WHERE IS_IDENTITY = 'YES' AND UPPER(TABLE_SCHEMA) NOT IN (?, 'AIRGAP_DATA')";
    private static final String SEQUENCES = "SELECT SEQUENCE_SCHEMA, SEQUENCE_NAME, BASE_VALUE FROM"
            + " INFORMATION_SCHEMA.SEQUENCES WHERE UPPER(SEQUENCE_SCHEMA) NOT IN (?, 'AIRGAP_DATA')";

    private final Map<List<String>, String> changes;
    private final Map<List<String>, String> sequences;
    private final List<String[]> identities;

    private Baseline(final Database database) throws Exception {
        this.changes = named(database.rows(Sql.of(TABLES), 3, SCHEMA));
        this.sequences = named(database.rows(Sql.of(SEQUENCES), 3, SCHEMA));
        this.identities = database.rows(Sql.of(IDENTITIES), 4, SCHEMA);
    }

    // Copies each table's rows into the baseline's schema, then reads what H2 says of the tables and sequences
    /**
     * @param database the database, opened beneath the dialect
     * @return its reference data, kept
     * @throws Exception what H2 throws
     */
    public static Baseline keep(final Database database) throws Exception {
        database.run(Sql.of("DROP SCHEMA IF EXISTS {} CASCADE", Sql.plain(SCHEMA)));
        database.run(Sql.of("CREATE SCHEMA {}", Sql.plain(SCHEMA)));
        for (final List<String> table : named(database.rows(Sql.of(TABLES), 3, SCHEMA)).keySet()) {
            database.run(Sql.of("CREATE TABLE {} AS SELECT * FROM {}", copyOf(table), name(table)));
        }
        return new Baseline(database);
    }

    /**
     * @param database the database, opened beneath the dialect
     * @return false, having changed nothing, where a table was made or dropped since: only the whole copy can put
     *     that back
     * @throws Exception what H2 throws
     */
    public boolean revert(final Database database) throws Exception {
        final Map<List<String>, String> now = named(database.rows(Sql.of(TABLES), 3, SCHEMA));
        if (!now.keySet().equals(changes.keySet())) {
            return false;
        }
        final List<List<String>> changed = new ArrayList<>();
        now.forEach((table, change) -> {
            if (!change.equals(changes.get(table))) {
                changed.add(table);
            }
        });
        database.run(Sql.of("SET REFERENTIAL_INTEGRITY FALSE"));
        try {
            putBack(database, changed);
        } finally {
            database.run(Sql.of("SET REFERENTIAL_INTEGRITY TRUE"));
        }
        changes.putAll(named(database.rows(Sql.of(TABLES), 3, SCHEMA)));
        return true;
    }

    private void putBack(final Database database, final List<List<String>> changed) throws Exception {
        for (final List<String> table : changed) {
            database.run(Sql.of("DELETE FROM {}", name(table)));
            database.run(Sql.of("INSERT INTO {} OVERRIDING SYSTEM VALUE SELECT * FROM {}", name(table), copyOf(table)));
        }
        restartIdentities(database, changed);
        restartSequences(database);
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
        final Map<List<String>, String> held = named(database.rows(Sql.of(SEQUENCES), 3, SCHEMA));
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

    // The copy of a table, named for its schema and name
    private static Sql copyOf(final List<String> table) {
        return Sql.of("{}.{}", Sql.plain(SCHEMA), Sql.name(table.get(0) + "." + table.get(1)));
    }

    private static Sql name(final List<String> table) {
        return Sql.name(table.get(0), table.get(1));
    }
}
