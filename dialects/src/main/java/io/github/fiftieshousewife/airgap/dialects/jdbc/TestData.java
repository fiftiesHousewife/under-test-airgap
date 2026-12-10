package io.github.fiftieshousewife.airgap.dialects.jdbc;

import io.github.fiftieshousewife.airgap.dialects.data.ClassPathFiles;
import io.github.fiftieshousewife.airgap.dialects.data.RowChanges;
import io.github.fiftieshousewife.airgap.dialects.data.SchemaChanges;
import io.github.fiftieshousewife.airgap.dialects.data.SchemaReplay;
import io.github.fiftieshousewife.airgap.dialects.data.TableCheck;
import io.github.fiftieshousewife.airgap.dialects.data.TableCsv;
import io.github.fiftieshousewife.airgap.dialects.written.ExpectedRows;
import io.github.fiftieshousewife.airgap.dialects.written.Row;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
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
     * Keeps each table's rows as they are, before a test's request, for {@link #differingRows} to compare after it.
     *
     * @param tables each {@code <database>/<table>}
     * @throws Exception what H2 throws
     */
    public static void watch(final String... tables) throws Exception {
        for (final String table : tables) {
            TableData.onTableIn(table, parts -> lookups -> {
                new RowChanges(lookups, parts[1]).keep();
                return null;
            });
        }
    }

    /**
     * @param expected each row a test expects its request changed, as {@code <database>/<table>}, then inserted,
     *     updated or deleted, then each column it compares and its value in turn
     * @return a sentence for each expected row the request didn't change and each row it changed unexpected
     * @throws Exception what H2 throws
     */
    public static String[] differingRows(final String[][] expected) throws Exception {
        final Map<String, List<Row>> byTable = Arrays.stream(expected).collect(Collectors.groupingBy(
                each -> each[0], LinkedHashMap::new, Collectors.mapping(TestData::rowOf, Collectors.toList())));
        final List<String> differing = new ArrayList<>();
        for (final Map.Entry<String, List<Row>> table : byTable.entrySet()) {
            TableData.onTableIn(table.getKey(), parts -> lookups -> differing.addAll(ExpectedRows.inTable(
                    table.getKey()).expecting(table.getValue().toArray(new Row[0]))
                    .differencesFrom(new RowChanges(lookups, parts[1]).changedSinceKept())));
        }
        return differing.toArray(new String[0]);
    }

    private static Row rowOf(final String[] expected) {
        final Row row = Row.of(expected[1]);
        IntStream.iterate(2, at -> at + 2).limit((expected.length - 1) / 2).forEach(at -> row.with(expected[at],
                expected[at + 1]));
        return row;
    }

    private static Callable<File> rowsOf(final String database, final String table) {
        return () -> ClassPathFiles.copied("airgap/data/" + database + "/" + table + ".csv");
    }
}
