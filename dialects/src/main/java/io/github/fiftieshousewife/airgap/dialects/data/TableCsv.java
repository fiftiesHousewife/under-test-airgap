package io.github.fiftieshousewife.airgap.dialects.data;

import io.github.fiftieshousewife.airgap.dialects.data.catalog.CatalogRows;
import io.github.fiftieshousewife.airgap.dialects.data.catalog.KnownCatalog;
import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.io.File;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;

/**
 * One table of a stand-in database: its columns, as H2 holds them, and its rows loaded in a state the explorer met (see
 * TableRows), in place of the rows it holds, with the checks of foreign keys off meanwhile, and its identity columns
 * started past the highest id loaded. The first load of a table reads every version of its rows from its CSV file into
 * the schema AIRGAP_DATA, so a later load only picks the state's. A binary column is kept as hex. With H2's own
 * commands, CSVWRITE and CSVREAD among them, built as Sql, beneath the dialect, the same in every mode.
 */
public final class TableCsv {

    static final Sql KEPT_IN = Sql.plain("AIRGAP_DATA");
    static final Sql ROW = Sql.name("AIRGAP_ROW");
    static final Sql OPTIONS = Sql.text("charset=UTF-8 caseSensitiveColumnNames=true");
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
        final List<String[]> all = KnownCatalog.rows(database, "columns of " + table,
                () -> new CatalogRows(database, table).of(COLUMNS, 5));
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
        database.run(Sql.of("SET REFERENTIAL_INTEGRITY FALSE"));
        try {
            KeyClashes.retried(() -> replacedBy(state));
        } finally {
            database.run(Sql.of("SET REFERENTIAL_INTEGRITY TRUE"));
        }
        new IdentityColumns(database, qualified(), columns).restart(Ranges.nextId(state));
    }

    // The rows deleted and the state's inserted in one transaction, again if a background insert clashes (KeyClashes)
    private void replacedBy(final String state) throws Exception {
        database.run(Sql.of("SET AUTOCOMMIT FALSE"));
        try {
            database.run(Sql.of("DELETE FROM {}", qualified()));
            if (!Ranges.only(state).isEmpty()) {
                database.run(Sql.of("INSERT INTO {} OVERRIDING SYSTEM VALUE SELECT {} FROM {} WHERE {}", qualified(),
                        each(true), kept(), Ranges.condition(ROW, state)));
            }
            database.run(Sql.of("COMMIT"));
        } finally {
            database.run(Sql.of("ROLLBACK"));
            database.run(Sql.of("SET AUTOCOMMIT TRUE"));
        }
    }

    // Every version of the table's rows, read from the file the first time, numbered as BIGINTs with an index
    void keptFrom(final Callable<File> rows) throws Exception {
        if ("0".equals(database.rows(Sql.of(EXISTS), 1, name()).get(0)[0])) {
            database.run(Sql.of("CREATE SCHEMA IF NOT EXISTS {}", KEPT_IN));
            database.run(Sql.of("CREATE TABLE {} AS SELECT * FROM CSVREAD({}, NULL, {})", kept(),
                    Sql.text(rows.call().getAbsolutePath()), OPTIONS));
            database.run(Sql.of("ALTER TABLE {} ALTER COLUMN {} SET DATA TYPE BIGINT", kept(), ROW));
            database.run(Sql.of("CREATE INDEX {}.{} ON {} ({})", KEPT_IN, Sql.name(name() + "_airgap_row"), kept(),
                    ROW));
        }
    }

    // The next value of its identity column, as #57, for the end of a state's ranges; nothing if it has none
    String nextId() throws Exception {
        return new IdentityColumns(database, qualified(), columns).nextId();
    }

    // Every table the application holds, lowercased
    static List<String> tablesIn(final Database database) throws Exception {
        return database.rows(Sql.of(TABLES), 1).stream().map(row -> row[0]).collect(Collectors.toList());
    }

    boolean isMissing() {
        return columns.isEmpty();
    }

    // The table's name as H2 holds it
    String name() {
        return columns.get(0)[1];
    }

    // Where each version of its rows is kept
    Sql kept() {
        return Sql.of("{}.{}", KEPT_IN, Sql.name(name()));
    }

    // Each column's name, as H2 holds it
    List<String> columnNames() {
        return columns.stream().map(column -> column[2]).collect(Collectors.toList());
    }

    // Each column's name, quoted
    Sql names() {
        return Sql.joined(", ", columns.stream().map(column -> Sql.name(column[2])).collect(Collectors.toList()));
    }

    // Each column of the kept versions, k, alike the table's, t, nulls too
    Sql alike() {
        return Sql.joined(" AND ", columns.stream().map(column -> Sql.of("k.{} IS NOT DISTINCT FROM t.{}",
                Sql.name(column[2]), Sql.name(column[2]))).collect(Collectors.toList()));
    }

    // Each column, a binary one as hex: read back from hex when loading, written as hex when writing out
    Sql each(final boolean loading) {
        return BinaryAsHex.each(columns, loading);
    }

    String schema() {
        return columns.get(0)[0];
    }

    Sql qualified() {
        return Sql.name(columns.get(0)[0], columns.get(0)[1]);
    }
}
