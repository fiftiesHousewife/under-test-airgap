package io.github.fiftieshousewife.airgap.dialects.data;

import java.io.File;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;

/**
 * One table of a stand-in database: its columns, as H2 holds them, and its rows loaded in a state the explorer met (see
 * TableRows), in place of the rows it holds, with the checks of foreign keys off meanwhile, and its identity columns
 * started past the highest id loaded. The first load of a table reads every version of its rows from its CSV file into
 * the schema AIRGAP_DATA, so a later load only picks the state's. A binary column is kept as hex. With H2's own
 * CSVWRITE and CSVREAD, which no DSL builds, beneath the dialect, the same in every mode.
 */
public final class TableCsv {

    static final String KEPT_IN = "AIRGAP_DATA";
    static final String ROW = "\"AIRGAP_ROW\"";
    static final String OPTIONS = "'charset=UTF-8 caseSensitiveColumnNames=true'";
    private static final String COLUMNS = "SELECT TABLE_SCHEMA, TABLE_NAME, COLUMN_NAME, DATA_TYPE, IS_IDENTITY FROM"
            + " INFORMATION_SCHEMA.COLUMNS WHERE LOWER(TABLE_NAME) = ? AND UPPER(TABLE_SCHEMA) NOT IN"
            + " ('INFORMATION_SCHEMA', 'AIRGAP_BASELINE', 'AIRGAP_DATA') ORDER BY TABLE_SCHEMA, ORDINAL_POSITION";
    private static final String TABLES = "SELECT DISTINCT LOWER(TABLE_NAME) FROM INFORMATION_SCHEMA.TABLES WHERE"
            + " TABLE_TYPE = 'BASE TABLE' AND UPPER(TABLE_SCHEMA) NOT IN ('INFORMATION_SCHEMA', 'PG_CATALOG',"
            + " 'AIRGAP_BASELINE', 'AIRGAP_DATA') ORDER BY 1";
    private static final String EXISTS = "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE UPPER(TABLE_SCHEMA) ="
            + " 'AIRGAP_DATA' AND TABLE_NAME = ?";

    private final Database database;
    private final List<String[]> columns;

    /**
     * @param database the database, opened beneath the dialect
     * @param table the table's name, lowercased; in the first schema that has it
     * @throws Exception what H2 throws
     */
    public TableCsv(final Database database, final String table) throws Exception {
        this.database = database;
        final List<String[]> all = new CatalogRows(database, table).of(COLUMNS, 5);
        this.columns = all.stream().filter(column -> column[0].equals(all.get(0)[0])).collect(Collectors.toList());
    }

    /**
     * @param rows the file of every version of the table's rows, read only if they aren't kept yet
     * @param state the numbers of the versions to load, as ranges, 1-40,42; none for a table met empty
     * @throws Exception what H2 throws, or the file's copying
     */
    public void load(final Callable<File> rows, final String state) throws Exception {
        if (isMissing()) {
            return;
        }
        if (!Ranges.only(state).isEmpty()) {
            keptFrom(rows);
        }
        database.run("SET REFERENTIAL_INTEGRITY FALSE");
        try {
            database.run("DELETE FROM " + qualified());
            if (!Ranges.only(state).isEmpty()) {
                database.run("INSERT INTO " + qualified() + " OVERRIDING SYSTEM VALUE SELECT " + each(true) + " FROM "
                        + kept() + " WHERE " + Ranges.condition(ROW, state));
            }
        } finally {
            database.run("SET REFERENTIAL_INTEGRITY TRUE");
        }
        new IdentityColumns(database, qualified(), columns).restart(Ranges.nextId(state));
    }

    // Every version of the table's rows, read from the file the first time
    void keptFrom(final Callable<File> rows) throws Exception {
        if ("0".equals(database.rows(EXISTS, 1, name()).get(0)[0])) {
            database.run("CREATE SCHEMA IF NOT EXISTS " + KEPT_IN);
            database.run("CREATE TABLE " + kept() + " AS SELECT * FROM CSVREAD(" + literal(rows.call()
                    .getAbsolutePath()) + ", NULL, " + OPTIONS + ")");
        }
    }

    // The next value of its identity column, as #57, for the end of a state's ranges; nothing if it has none
    String nextId() throws Exception {
        return new IdentityColumns(database, qualified(), columns).nextId();
    }

    // Every table the application holds, lowercased
    static List<String> tablesIn(final Database database) throws Exception {
        return database.rows(TABLES, 1).stream().map(row -> row[0]).collect(Collectors.toList());
    }

    boolean isMissing() {
        return columns.isEmpty();
    }

    // The table's name as H2 holds it
    String name() {
        return columns.get(0)[1];
    }

    // Where each version of its rows is kept
    String kept() {
        return KEPT_IN + "." + quoted(name());
    }

    // Each column's name, quoted
    String names() {
        return columns.stream().map(column -> quoted(column[2])).collect(Collectors.joining(", "));
    }

    // Each column of the kept versions, k, alike the table's, t, nulls too
    String alike() {
        return columns.stream().map(column -> "k." + quoted(column[2]) + " IS NOT DISTINCT FROM t."
                + quoted(column[2])).collect(Collectors.joining(" AND "));
    }

    // Each column, a binary one as hex: read back from hex when loading, written as hex when writing out
    String each(final boolean loading) {
        return columns.stream().map(column -> expression(column, loading)).collect(Collectors.joining(", "));
    }

    private static String expression(final String[] column, final boolean loading) {
        final String name = quoted(column[2]);
        if (!isBinary(column)) {
            return name;
        }
        return loading ? "HEXTORAW(" + name + ")" : "RAWTOHEX(" + name + ") AS " + name;
    }

    private static boolean isBinary(final String[] column) {
        final String type = column[3].toUpperCase(Locale.ROOT);
        return type.startsWith("BINARY") || type.contains("BLOB");
    }

    String schema() {
        return columns.get(0)[0];
    }

    String qualified() {
        return quoted(columns.get(0)[0]) + "." + quoted(columns.get(0)[1]);
    }

    private static String quoted(final String name) {
        return '"' + name.replace("\"", "\"\"") + '"';
    }

    static String literal(final String text) {
        return "'" + text.replace("'", "''") + "'";
    }
}
