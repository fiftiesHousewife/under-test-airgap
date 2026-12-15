package io.github.fiftieshousewife.airgap.dialects.jdbc;

import io.github.fiftieshousewife.airgap.dialects.StatementListener;
import io.github.fiftieshousewife.airgap.dialects.data.DataFolder;
import io.github.fiftieshousewife.airgap.dialects.data.DatabaseNames;
import io.github.fiftieshousewife.airgap.dialects.data.FolderWatch;
import io.github.fiftieshousewife.airgap.dialects.data.ForeignKeys;
import io.github.fiftieshousewife.airgap.dialects.data.SchemaChanges;
import io.github.fiftieshousewife.airgap.dialects.data.SchemaColumns;
import io.github.fiftieshousewife.airgap.dialects.data.TableRows;
import io.github.fiftieshousewife.airgap.dialects.data.Transaction;
import io.github.fiftieshousewife.airgap.dialects.data.WrittenTables;
import io.github.fiftieshousewife.airgap.dialects.data.catalog.KnownCatalog;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The rows of each table of a stand-in database as a generated test needs them, kept as the explorer runs (see TestData
 * for loading and checking them). Once the explorer has made the data folder, a table a statement writes to is marked,
 * and its state kept the first time a statement names it after, before it runs: the data that request met. Each version
 * of a row is kept once (see TableRows); each state, a line in the folder's log naming the versions it held. A
 * database's first statement once the folder is made keeps every table in a log of its own: the explorer's start.
 */
public final class TableData {

    private static final String EVERY_TABLE = "*";
    private static final Set<String> MARKED = ConcurrentHashMap.newKeySet();
    private static final Set<String> EVER_WRITTEN = ConcurrentHashMap.newKeySet();
    private static final Set<String> STARTED = ConcurrentHashMap.newKeySet();
    private static volatile File folder;
    private static volatile File log;

    private TableData() {
    }

    /**
     * Writes out the tables the application reads after a write, once the folder beside the log exists, and every
     * table of each database open then; an earlier run's folder and logs removed first, or if they can't be, nothing
     * written out.
     *
     * @param into the data's log, {@code <report>-data.jsonl}, its files in the folder {@code <report>-data}; or
     *     null, outside a test bench run, to write out nothing
     */
    public static void captureInto(final File into) {
        log = into;
        folder = into != null && DataFolder.cleared(DataFolder.beside(into), into, DataFolder.startOf(into),
                SchemaColumns.beside(into), SchemaColumns.lengthsBeside(into), SchemaColumns.madeBeside(into))
                ? DataFolder.beside(into) : null;
        SchemaChanges.forgotten();
        KnownCatalog.forgotten();
        EVER_WRITTEN.clear();
        if (folder != null) {
            FolderWatch.whenMade(folder, TableData::startedEach);
        }
    }

    // Once the folder is made: every table of each database open then, though no statement has run on it since
    private static void startedEach() {
        StartedCopies.names().stream().filter(STARTED::add)
                .forEach(name -> writeOut(folder, name + "/" + EVERY_TABLE, StatementListener.NONE));
        DataFolder.startWritten(log);
    }

    // Work on the database a state names, given the state's parts: database, table and ranges; a state of a table
    // alone is in the one database started. Fails if no stand-in database the application started has the state's
    // name, or the name DatabaseNames maps it to, rather than load nothing
    static void onTableIn(final String state, final Function<String[], Opened.Work<?>> work) throws Exception {
        final List<String> started = StartedCopies.names();
        final String[] parts = DataFolder.partsOf(DatabaseNames.withDatabase(state, started));
        final String database = DatabaseNames.startedAs(parts[0], started);
        if (!started.contains(database)) {
            throw new IllegalStateException("airgap: the data " + state + " names the database " + parts[0]
                    + ", but the stand-in databases the application started are " + started);
        }
        StartedCopies.onEach(each -> each.equals(database) ? work.apply(parts) : ignoredLookups -> null);
    }

    // Before a statement runs: each marked table it names is written out, as the stand-in's own work, unrecorded, so
    // what is written out is the data before it; then a write marks its table, in the database it is on, written out
    // first if it wasn't marked, so the first state a request keeps of a table it writes to is the one it met. A table
    // the statement's own transaction has written stays marked until it ends: another connection can't see its rows.
    static void ran(final String sql, final ListenedCall call) {
        final File into = folder;
        if (into == null || !into.isDirectory()) {
            return;
        }
        final String name = Opened.nameOf(call.getDatabase());
        if (STARTED.add(name)) {
            writeOut(into, name + "/" + EVERY_TABLE, call.getListener());
        }
        OwnWork.schemaChanged(sql, call, log);
        final String written = WrittenTables.writtenBy(sql, name);
        toWriteOut(sql, call).forEach(marked -> writeOut(into, marked, call.getListener()));
        if (written != null) {
            MARKED.add(written);
            EVER_WRITTEN.add(written);
            call.getTransaction().wrote(written);
        }
    }

    // The marked tables a statement names, unmarked; each table a foreign key ties to the one it writes that any
    // statement has written, marked or kept since, as the database checks it with no statement naming it; but for
    // those its own open transaction wrote; and the one it writes, the first time (see Transaction)
    private static List<String> toWriteOut(final String sql, final ListenedCall call) {
        final String name = Opened.nameOf(call.getDatabase());
        final String written = WrittenTables.writtenBy(sql, name);
        final Transaction open = call.getTransaction();
        final Set<String> tied = written == null ? Collections.<String>emptySet()
                : ForeignKeys.tiedTo(written, database -> OwnWork.keysOf(database, call.getListener()));
        final List<String> out = MARKED.stream().filter(marked -> WrittenTables.isNamedIn(sql, name, marked)
                || tied.contains(marked)).filter(marked -> !open.holds(marked)).filter(MARKED::remove)
                .collect(Collectors.toCollection(ArrayList::new));
        tied.stream().filter(EVER_WRITTEN::contains).filter(table -> !out.contains(table) && !open.holds(table))
                .forEach(out::add);
        return open.toWriteOut(out, written);
    }

    // The tables a transaction wrote, once it has ended: written out again the next time a statement names them
    static void markedAgain(final List<String> tables) {
        MARKED.addAll(tables);
    }

    // A table that can't be written out is left out: the application's own statement runs as it would
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // JDBC by reflection declares Exception
    private static void writeOut(final File into, final String marked, final StatementListener listener) {
        try {
            listener.unrecorded(() -> {
                onTableIn(marked, parts -> lookups -> DataFolder.logged(new TableRows(lookups, parts[1])
                        .written(into, parts[0]), EVERY_TABLE.equals(parts[1])
                        ? SchemaColumns.loggedBeside(lookups, parts[0], log) : log));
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
