package io.github.fiftieshousewife.airgap.dialects.jdbc;

import io.github.fiftieshousewife.airgap.dialects.StatementListener;
import io.github.fiftieshousewife.airgap.dialects.data.ClassPathFiles;
import io.github.fiftieshousewife.airgap.dialects.data.DataFolder;
import io.github.fiftieshousewife.airgap.dialects.data.TableCheck;
import io.github.fiftieshousewife.airgap.dialects.data.TableCsv;
import io.github.fiftieshousewife.airgap.dialects.data.TableRows;
import io.github.fiftieshousewife.airgap.dialects.data.WrittenTables;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The rows of each table of a stand-in database as a generated test needs them: kept while the explorer runs, loaded
 * and checked for a test. Once the explorer has made the data folder, a table a statement writes to is marked, and its
 * state kept the first time a statement names it after, before it runs: the data that request met. Each version of a
 * row is kept once (see TableRows); each state, a line in the folder's log naming the versions it held. A database's
 * first statement once the folder is made keeps every table first, in a log of its own: the explorer's start.
 */
public final class TableData {

    private static final String EVERY_TABLE = "*";
    private static final Set<String> MARKED = ConcurrentHashMap.newKeySet();
    private static final Set<String> STARTED = ConcurrentHashMap.newKeySet();
    private static volatile File folder;
    private static volatile File log;

    private TableData() {
    }

    /**
     * Writes out the tables the application reads after a write, once the folder beside the log exists; an earlier
     * run's folder and logs removed first, or if they can't be, nothing written out.
     *
     * @param into the data's log, {@code <report>-data.jsonl}, its files in the folder {@code <report>-data}; or
     *     null, outside a local start, to write out nothing
     */
    public static void captureInto(final File into) {
        log = into;
        folder = into != null && DataFolder.cleared(DataFolder.beside(into), into, DataFolder.startOf(into))
                ? DataFolder.beside(into) : null;
    }

    /**
     * Loads each table's data in place of its rows: then the databases count as changed, and the next revert puts them
     * back.
     *
     * @param data each {@code <database>/<table>@<ranges>}, of the rows in {@code airgap/data/<database>/<table>.csv}
     * @throws Exception what H2 throws, or if a file isn't on the class path
     */
    public static void load(final String... data) throws Exception {
        for (final String each : data) {
            onTableIn(each, parts -> lookups -> {
                new TableCsv(lookups, parts[1]).load(rowsOf(parts[0], parts[1]), parts[2]);
                return null;
            });
        }
        StartedCopies.ran("DELETE");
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
            onTableIn(each, parts -> lookups -> {
                final String difference = new TableCheck(lookups, parts[1])
                        .difference(rowsOf(parts[0], parts[1]), parts[2]);
                return difference.isEmpty() ? null : differing.add(parts[0] + "/" + parts[1] + ": " + difference);
            });
        }
        return differing.toArray(new String[0]);
    }

    // Work on the database a state names, given the state's parts: database, table and ranges
    private static void onTableIn(final String state, final Function<String[], Opened.Work<?>> work) throws Exception {
        final String[] parts = state.split("[/@]", -1);
        StartedCopies.onEach(database -> database.equals(parts[0]) ? work.apply(parts) : lookups -> null);
    }

    private static Callable<File> rowsOf(final String database, final String table) {
        return () -> ClassPathFiles.copied("airgap/data/" + database + "/" + table + ".csv");
    }

    // Before a statement runs: each marked table it names is written out, as the stand-in's own work, unrecorded, so
    // what is written out is the data before it; then a write marks its table, in the database it is on, written out
    // first if it wasn't marked, so the first state a request keeps of a table it writes to is the one it met
    static void ran(final String sql, final String database, final StatementListener listener) {
        final File into = folder;
        if (into == null || !into.isDirectory()) {
            return;
        }
        final String name = Opened.nameOf(database);
        if (STARTED.add(name)) {
            writeOut(into, name + "/" + EVERY_TABLE, listener);
        }
        final String written = WrittenTables.writtenBy(sql, name);
        withFirstWrite(MARKED.stream().filter(marked -> WrittenTables.isNamedIn(sql, name, marked))
                .filter(MARKED::remove).collect(Collectors.toCollection(ArrayList::new)), written)
                .forEach(marked -> writeOut(into, marked, listener));
        if (written != null) {
            MARKED.add(written);
        }
    }

    // The marked tables a statement names, and the table it writes to if that wasn't marked: nothing has changed it
    // since it was last written out, but this request's first state of it must be the one before its write
    private static List<String> withFirstWrite(final List<String> named, final String written) {
        if (written != null && !named.contains(written)) {
            named.add(written);
        }
        return named;
    }

    // A table that can't be written out is left out: the application's own statement runs as it would
    private static void writeOut(final File into, final String marked, final StatementListener listener) {
        try {
            listener.unrecorded(() -> {
                onTableIn(marked, parts -> lookups -> DataFolder.logged(new TableRows(lookups, parts[1])
                        .written(into, parts[0]), EVERY_TABLE.equals(parts[1]) ? DataFolder.startOf(log) : log));
                return null;
            });
        } catch (Exception unwritten) {
            retried(marked);
        }
    }

    // A table left out is tried again; every table, at the start, is not, since it names no table
    private static void retried(final String marked) {
        if (!marked.endsWith("/" + EVERY_TABLE)) {
            MARKED.add(marked);
        }
    }
}
