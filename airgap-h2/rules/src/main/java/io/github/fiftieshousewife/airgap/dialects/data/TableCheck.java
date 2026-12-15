package io.github.fiftieshousewife.airgap.dialects.data;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;

/**
 * Whether one table of a stand-in database holds the rows of a state the explorer met, such as its state as the
 * explorer started: the state's versions are copied, with the table's own column types, beside the kept versions in
 * AIRGAP_DATA, compared both ways, and the copy dropped. Rows are compared as sets, each column by its value, nulls
 * alike. With H2's own commands, beneath the dialect.
 */
@SuppressFBWarnings(value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "Database throws what H2 throws, as it is")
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
     * @param state the numbers of the versions it should hold, as ranges, 1-40,42, none for a table met empty; and
     *     after a semicolon, the columns set afresh at each start, which aren't compared, as {@code 1-40;created_at};
     *     {@code ~made} among them leaves out the keys, dates, times and random ids a test's run makes afresh (see
     *     MadeColumns)
     * @return how its rows differ from the state's, such as {@code 2 rows the explorer didn't meet, 1 row it met
     *     missing}, and the column that alone makes them differ if one does, as {@code , differing in "updated"};
     *     nothing if they don't, or the database has no such table
     * @throws Exception what H2 throws, or the file's copying
     */
    public String difference(final Callable<File> rows, final String state) throws Exception {
        final TableCsv table = new TableCsv(database, named);
        if (table.isMissing()) {
            return "";
        }
        final Sql copy = Sql.of("{}.{}", TableCsv.KEPT_IN, Sql.name(table.name() + " as met"));
        final String[] rangesAndColumns = state.split(";", -1);
        try {
            madeAs(table, copy);
            if (!Ranges.only(rangesAndColumns[0]).isEmpty()) {
                table.keptFrom(rows);
                copied(table, copy, rangesAndColumns[0]);
            }
            final List<String> compared = namesBut(table.columnNames(), leftOut(copy, state));
            return compared.isEmpty() ? counted(table.qualified(), copy)
                    : comparedWith(compared, table.qualified(), copy);
        } finally {
            database.run(Sql.of("DROP TABLE IF EXISTS {}", copy));
        }
    }

    // An empty copy of the table, with its columns' types, to hold the state's versions
    private void madeAs(final TableCsv table, final Sql copy) throws Exception {
        database.run(Sql.of("CREATE SCHEMA IF NOT EXISTS {}", TableCsv.KEPT_IN));
        database.run(Sql.of("DROP TABLE IF EXISTS {}", copy));
        database.run(Sql.of("CREATE TABLE {} AS SELECT {} FROM {} WITH NO DATA", copy, table.names(),
                table.qualified()));
    }

    // The state's versions of the table's rows, copied from those kept
    private void copied(final TableCsv table, final Sql copy, final String ranges) throws Exception {
        database.run(Sql.of("INSERT INTO {} SELECT {} FROM {} WHERE {}", copy, table.each(true), table.kept(),
                Ranges.condition(TableCsv.ROW, ranges)));
    }

    // The columns the state names after its ranges, and with ~made among them, the table's made columns, judged
    // with the rows met in the copy
    private String leftOut(final Sql copy, final String state) throws Exception {
        final String[] rangesAndColumns = state.split(";", -1);
        final String named = rangesAndColumns.length > 1 ? rangesAndColumns[1] : "";
        return Arrays.asList(named.split(",")).contains(MadeColumns.MARKER)
                ? named + "," + MadeColumns.of(database, this.named, copy) : named;
    }

    // A table every column of which is left out, such as one joining two others by their keys, by its rows' count
    private String counted(final Sql table, final Sql copy) throws Exception {
        final long held = Long.parseLong(database.rows(Sql.of("SELECT COUNT(*) FROM {}", table), 1).get(0)[0]);
        final long met = Long.parseLong(database.rows(Sql.of("SELECT COUNT(*) FROM {}", copy), 1).get(0)[0]);
        return described(Math.max(0, held - met), Math.max(0, met - held));
    }

    // The table's column names, but for those named, joined by commas, in any case
    private static List<String> namesBut(final List<String> names, final String left) {
        final List<String> out = Arrays.asList(left.toLowerCase(Locale.ROOT).split(","));
        return names.stream().filter(name -> !out.contains(name.toLowerCase(Locale.ROOT)))
                .collect(Collectors.toList());
    }

    private String comparedWith(final List<String> compared, final Sql table, final Sql copy) throws Exception {
        final long more = count(compared, table, copy);
        final long missing = count(compared, copy, table);
        return more == missing && more > 0 ? described(more, missing) + differingIn(compared, table, copy)
                : described(more, missing);
    }

    // The one column whose values alone make the rows differ, as ", differing in <column>"; nothing if no one does.
    // Asked only when as many rows differ each way, so a whole extra row, which leaving a column out can merge with
    // another, is never put down to a column
    private String differingIn(final List<String> compared, final Sql table, final Sql copy) throws Exception {
        for (final String column : compared) {
            final List<String> rest = namesBut(compared, column);
            if (!rest.isEmpty() && count(rest, table, copy) == 0 && count(rest, copy, table) == 0) {
                return ", differing in " + Sql.name(column);
            }
        }
        return "";
    }

    // How many rows of one table the other doesn't hold
    private long count(final List<String> names, final Sql from, final Sql less) throws Exception {
        final Sql columns = Sql.joined(", ", names.stream().map(Sql::name).collect(Collectors.toList()));
        return Long.parseLong(database.rows(Sql.of("SELECT COUNT(*) FROM (SELECT {} FROM {} EXCEPT SELECT {} FROM {})",
                columns, from, columns, less), 1).get(0)[0]);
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
