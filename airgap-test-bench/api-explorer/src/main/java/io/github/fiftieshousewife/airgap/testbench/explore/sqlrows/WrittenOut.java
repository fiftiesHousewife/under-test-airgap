package io.github.fiftieshousewife.airgap.testbench.explore.sqlrows;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.data.DataFolder;
import io.github.fiftieshousewife.airgap.dialects.data.TableRows;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.StandInDatabases;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Writes out the state of a table the explorer wrote with SQL, as the stand-in writes out one the application wrote:
 * its rows kept in the data folder, and a line naming the state in the stand-in's log, {@code <report>-data.jsonl},
 * marked as the explorer's, so the log's order is the order the states were written out in. The stand-in writes
 * out only the tables the application's statements write, so without it a request that reads the table would name
 * the state before the explorer's rows, and its test would start without them. Nothing is written out until the data
 * folder is made, as the stand-in writes nothing out.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Beside the SQL record, in the loop's own folder")
public final class WrittenOut {

    private static final String RECORD_ENDING = "-sql.jsonl";
    private static final String BY = "by";
    private static final String EXPLORER = "explorer";
    private final Connection connection;
    private final File record;
    private final File data;
    private final File log;

    /**
     * @param connection the explorer's connection to a stand-in database, over its server
     * @param record the SQL record, beside which the agent lists the databases it serves and the data is kept
     */
    @SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "The explorer's connection, used as it is")
    public WrittenOut(final Connection connection, final File record) {
        this.connection = connection;
        this.record = record;
        this.data = new File(stemOf(record) + "-data");
        this.log = new File(stemOf(record) + "-data.jsonl");
    }

    /**
     * @param line a line of the data's log
     * @return whether the explorer wrote it out
     */
    public static boolean isExplorers(final Map<?, ?> line) {
        return EXPLORER.equals(line.get(BY));
    }

    private static String stemOf(final File record) {
        return record.getPath().substring(0, record.getPath().length() - RECORD_ENDING.length());
    }

    /**
     * Writes out the table's state, in the database named as the agent's list of servers names the one the connection
     * reaches; a table that can't be written out is left out, as the stand-in leaves one out, and the next request
     * that names it in a write keeps its state.
     *
     * @param table the table, by its name in any case
     */
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // the dialects' work on a database declares Exception
    public void table(final String table) {
        if (!data.isDirectory()) {
            return;
        }
        try {
            final Optional<String> name = StandInDatabases.nameOf(connection, StandInDatabases.beside(record));
            if (name.isPresent()) {
                logged(new TableRows(new ConnectionDatabase(connection), table.toLowerCase(Locale.ROOT))
                        .written(data, name.get()));
            }
        } catch (Exception unwritten) {
            return;
        }
    }

    // Each state a line of the log, marked as the explorer's
    private void logged(final List<String> states) throws IOException {
        final StringBuilder lines = new StringBuilder();
        for (final String state : states) {
            final Map<String, String> line = new LinkedHashMap<>();
            line.put("table", DataFolder.partsOf(state)[1]);
            line.put("data", state);
            line.put(BY, EXPLORER);
            lines.append(JsonWriting.of(line)).append('\n');
        }
        Files.write(log.toPath(), lines.toString().getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE,
                StandardOpenOption.APPEND);
    }
}
