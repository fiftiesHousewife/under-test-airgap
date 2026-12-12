package io.github.fiftieshousewife.airgap.dialects.jdbc;

import io.github.fiftieshousewife.airgap.dialects.data.ClassPathFiles;
import io.github.fiftieshousewife.airgap.dialects.data.RowChanges;
import io.github.fiftieshousewife.airgap.dialects.data.SchemaChanges;
import io.github.fiftieshousewife.airgap.dialects.data.SchemaReplay;
import io.github.fiftieshousewife.airgap.dialects.data.TableCheck;
import io.github.fiftieshousewife.airgap.dialects.data.TableCsv;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The data a generated test needs, as the explorer met it (see TableData): loaded in place of a table's rows, and each
 * table checked against its state at the explorer's start. Each state's versions are read from the class path, from
 * {@code airgap/data/<database>/<table>.csv}.
 */
public final class TestData {

    private static final List<String> WATCHED = new ArrayList<>();

    private TestData() {
    }

    /**
     * Loads each table's data in place of its rows, after the schema's changes the data names: then the databases
     * count as changed, and the next revert puts them back.
     *
     * @param data each {@code <database>/<table>@<ranges>}, of the rows in {@code airgap/data/<database>/<table>.csv};
     *     or {@code <database>/~schema@<n>}, the first n changes, {@code airgap/data/<database>/~schema/<number>.sql}
     * @throws Exception what H2 throws, or if a file isn't on the class path
     */
    public static void load(final String... data) throws Exception {
        final Map<Boolean, List<String>> changesOrNot = Arrays.stream(data)
                .collect(Collectors.partitioningBy(each -> each.contains("/" + SchemaChanges.TABLE + "@")));
        for (final String each : changesOrNot.get(true)) {
            TableData.onTableIn(each, parts -> lookups -> replayed(lookups, parts[0], Integer.parseInt(parts[2])));
        }
        for (final String each : changesOrNot.get(false)) {
            TableData.onTableIn(each, parts -> lookups -> {
                new TableCsv(lookups, parts[1]).load(rowsOf(parts[0], parts[1]), parts[2]);
                return null;
            });
        }
        StartedCopies.ran("DELETE");
    }

    // The schema's changes a state names replayed first, so a table made at run time is there for its rows, but for
    // those an earlier test replayed since the last revert; the database then counts as reshaped, and the next revert
    // puts back its whole copy
    private static Void replayed(final Lookups lookups, final String database, final int upTo) throws Exception {
        final int from = StartedCopies.replayed(database) + 1;
        if (SchemaReplay.replayed(lookups, IntStream.rangeClosed(from, upTo).toArray(), number -> ClassPathFiles.copied(
                "airgap/data/" + database + "/" + SchemaChanges.TABLE + "/" + number + ".sql"))) {
            StartedCopies.replayedUpTo(database, upTo);
            StartedCopies.ran("CREATE");
        }
        return null;
    }

    /**
     * Checks each table against a state, as the generated tests' first setup does with the states at the explorer's
     * start.
     *
     * @param data each as {@link #load} takes it
     * @return for each table whose rows differ, {@code <database>/<table>: } and what differs
     * @throws Exception what H2 throws, or if a file isn't on the class path
     */
    public static String[] differing(final String... data) throws Exception {
        final List<String> differing = new ArrayList<>();
        for (final String each : data) {
            TableData.onTableIn(each, parts -> lookups -> {
                final String difference = new TableCheck(lookups, parts[1])
                        .difference(rowsOf(parts[0], parts[1]), parts[2]);
                return difference.isEmpty() ? null : differing.add(parts[0] + "/" + parts[1] + ": " + difference);
            });
        }
        return differing.toArray(new String[0]);
    }

    /**
     * Keeps each table's rows as they are, before a test's request, for {@link #rowsWritten} to compare after it.
     *
     * @param tables each {@code <database>/<table>}, or the table alone when the application started one database
     * @throws Exception what H2 throws
     */
    public static void watch(final String... tables) throws Exception {
        synchronized (WATCHED) {
            WATCHED.clear();
            WATCHED.addAll(Arrays.asList(tables));
        }
        for (final String table : tables) {
            TableData.onTableIn(table, parts -> lookups -> {
                new RowChanges(lookups, parts[1]).keep();
                return null;
            });
        }
    }

    /**
     * @return each row the request inserted, updated or deleted in the tables {@link #watch} kept: its table, as
     *     watch was given it, then inserted, updated or deleted, then each column and its value in turn; every
     *     column of a row inserted or deleted, and the key and the columns an update changed
     * @throws Exception what H2 throws
     */
    public static String[][] rowsWritten() throws Exception {
        final List<String[]> written = new ArrayList<>();
        final List<String> tables;
        synchronized (WATCHED) {
            tables = new ArrayList<>(WATCHED);
        }
        for (final String table : tables) {
            TableData.onTableIn(table, parts -> lookups -> written.addAll(new RowChanges(lookups, parts[1])
                    .changedSinceKept().stream().map(row -> row.inTable(table)).collect(Collectors.toList())));
        }
        return written.toArray(new String[0][]);
    }

    private static Callable<File> rowsOf(final String database, final String table) {
        return () -> ClassPathFiles.copied("airgap/data/" + database + "/" + table + ".csv");
    }
}
