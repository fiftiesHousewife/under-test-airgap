package io.github.fiftieshousewife.airgap.dialects.data;

import java.io.File;
import java.util.concurrent.Callable;

/**
 * Whether one table of a stand-in database holds the rows of a state the explorer met, such as its state as the
 * explorer started: the state's versions are copied, with the table's own column types, beside the kept versions in
 * AIRGAP_DATA, compared both ways, and the copy dropped. Rows are compared as sets, each column by its value, nulls
 * alike. With H2's own commands, beneath the dialect.
 */
public final class TableCheck {

    private final Database database;
    private final String named;

    /**
     * @param database the database, opened beneath the dialect
     * @param table the table's name, lowercased; in the first schema that has it
     */
    public TableCheck(final Database database, final String table) {
        this.database = database;
        this.named = table;
    }

    /**
     * @param rows the file of every version of the table's rows, read only if they aren't kept yet
     * @param state the numbers of the versions it should hold, as ranges, 1-40,42; none for a table met empty
     * @return how its rows differ from the state's, such as {@code 2 rows the explorer didn't meet, 1 row it met
     *     missing}; nothing if they don't, or the database has no such table
     * @throws Exception what H2 throws, or the file's copying
     */
    public String difference(final Callable<File> rows, final String state) throws Exception {
        final TableCsv table = new TableCsv(database, named);
        if (table.isMissing()) {
            return "";
        }
        final String copy = TableCsv.KEPT_IN + ".\"" + table.name().replace("\"", "\"\"") + " as met\"";
        try {
            madeAs(table, copy);
            if (!state.isEmpty()) {
                table.keptFrom(rows);
                database.run("INSERT INTO " + copy + " SELECT " + table.each(true) + " FROM " + table.kept()
                        + " WHERE " + Ranges.condition(TableCsv.ROW, state));
            }
            return described(count(table, table.qualified(), copy), count(table, copy, table.qualified()));
        } finally {
            database.run("DROP TABLE IF EXISTS " + copy);
        }
    }

    // An empty copy of the table, with its columns' types, to hold the state's versions
    private void madeAs(final TableCsv table, final String copy) throws Exception {
        database.run("CREATE SCHEMA IF NOT EXISTS " + TableCsv.KEPT_IN);
        database.run("DROP TABLE IF EXISTS " + copy);
        database.run("CREATE TABLE " + copy + " AS SELECT " + table.names() + " FROM " + table.qualified()
                + " WITH NO DATA");
    }

    // How many rows of one table the other doesn't hold
    private long count(final TableCsv table, final String from, final String less) throws Exception {
        return Long.parseLong(database.rows("SELECT COUNT(*) FROM (SELECT " + table.names() + " FROM " + from
                + " EXCEPT SELECT " + table.names() + " FROM " + less + ")", 1).get(0)[0]);
    }

    private static String described(final long more, final long missing) {
        if (more == 0 && missing == 0) {
            return "";
        }
        return rows(more) + " the explorer didn't meet, " + rows(missing) + " it met missing";
    }

    private static String rows(final long count) {
        return count + (count == 1 ? " row" : " rows");
    }
}
