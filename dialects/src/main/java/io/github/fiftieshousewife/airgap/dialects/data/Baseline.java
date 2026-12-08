package io.github.fiftieshousewife.airgap.dialects.data;

import java.util.ArrayList;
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

    private final Map<String, String> changes;
    private final Map<String, String> sequences;
    private final List<String[]> identities;

    private Baseline(final Database database) throws Exception {
        this.changes = named(database.rows(TABLES, 3, SCHEMA));
        this.sequences = named(database.rows(SEQUENCES, 3, SCHEMA));
        this.identities = database.rows(IDENTITIES, 4, SCHEMA);
    }

    // Copies each table's rows into the baseline's schema, then reads what H2 says of the tables and sequences
    /**
     * @param database the database, opened beneath the dialect
     * @return its reference data, kept
     * @throws Exception what H2 throws
     */
    public static Baseline keep(final Database database) throws Exception {
        database.run("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
        database.run("CREATE SCHEMA " + SCHEMA);
        for (final String table : named(database.rows(TABLES, 3, SCHEMA)).keySet()) {
            database.run("CREATE TABLE " + copyOf(table) + " AS SELECT * FROM " + table);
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
        final Map<String, String> now = named(database.rows(TABLES, 3, SCHEMA));
        if (!now.keySet().equals(changes.keySet())) {
            return false;
        }
        final List<String> changed = new ArrayList<>();
        now.forEach((table, change) -> {
            if (!change.equals(changes.get(table))) {
                changed.add(table);
            }
        });
        database.run("SET REFERENTIAL_INTEGRITY FALSE");
        try {
            putBack(database, changed);
        } finally {
            database.run("SET REFERENTIAL_INTEGRITY TRUE");
        }
        changes.putAll(named(database.rows(TABLES, 3, SCHEMA)));
        return true;
    }

    private void putBack(final Database database, final List<String> changed) throws Exception {
        for (final String table : changed) {
            database.run("DELETE FROM " + table);
            database.run("INSERT INTO " + table + " OVERRIDING SYSTEM VALUE SELECT * FROM " + copyOf(table));
        }
        restartIdentities(database, changed);
        restartSequences(database);
    }

    private void restartIdentities(final Database database, final List<String> changed) throws Exception {
        for (final String[] identity : identities) {
            if (changed.contains(name(identity[0], identity[1]))) {
                database.run("ALTER TABLE " + name(identity[0], identity[1]) + " ALTER COLUMN "
                        + quoted(identity[2]) + " RESTART WITH " + Long.parseLong(identity[3]));
            }
        }
    }

    private void restartSequences(final Database database) throws Exception {
        for (final Map.Entry<String, String> now : named(database.rows(SEQUENCES, 3, SCHEMA)).entrySet()) {
            final String kept = sequences.get(now.getKey());
            if (kept != null && !kept.equals(now.getValue())) {
                database.run("ALTER SEQUENCE " + now.getKey() + " RESTART WITH " + Long.parseLong(kept));
            }
        }
    }

    // Each row's first two columns as a quoted name, and its third
    private static Map<String, String> named(final List<String[]> rows) {
        final Map<String, String> named = new LinkedHashMap<>();
        rows.forEach(row -> named.put(name(row[0], row[1]), String.valueOf(row[2])));
        return named;
    }

    private static String copyOf(final String table) {
        return SCHEMA + "." + quoted(table);
    }

    private static String name(final String schema, final String table) {
        return quoted(schema) + "." + quoted(table);
    }

    private static String quoted(final String name) {
        return '"' + name.replace("\"", "\"\"") + '"';
    }
}
