package io.github.fiftieshousewife.airgap.testbench.explore.keys;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.record.GrowingFile;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Consumer;

/**
 * What the stand-in's schema holds about each column, each named table.column in lower case with no schema, as the
 * SQL record's mapping names columns: the column each foreign key column refers to, and each text column's most
 * characters. Read from the logs beside the SQL record as they grow: the stand-in writes them as it first writes out
 * each database's tables, which may be after the explorer starts.
 */
public final class ColumnFacts {

    private final Map<String, String> referred = new HashMap<>();
    private final Map<String, Integer> characters = new HashMap<>();
    private final Log keys;
    private final Log lengths;

    private ColumnFacts(final File keys, final File lengths) {
        this.keys = new Log(keys, this::addKeys);
        this.lengths = new Log(lengths, this::addLengths);
    }

    /**
     * @param record the SQL record, calls-sql.jsonl, its logs calls-foreign-keys.jsonl and calls-columns.jsonl beside
     *     it
     * @return the facts they hold, read again each time a log grows
     */
    public static ColumnFacts beside(final File record) {
        return new ColumnFacts(besideAs(record, "-foreign-keys.jsonl"), besideAs(record, "-columns.jsonl"));
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Beside the SQL record the loop names")
    private static File besideAs(final File record, final String ending) {
        return new File(record.getAbsoluteFile().getParentFile(), record.getName().replace("-sql.jsonl", ending));
    }

    /**
     * @param keys the foreign keys log's lines, one key column each
     * @param lengths the text columns log's lines, one column each
     * @return the facts they hold
     */
    public static ColumnFacts read(final String keys, final String lengths) {
        final ColumnFacts facts = new ColumnFacts(null, null);
        facts.addKeys(keys);
        facts.addLengths(lengths);
        return facts;
    }

    /**
     * @param column a column, table.column
     * @return the column it refers to, if it is a foreign key's
     */
    public Optional<String> referredBy(final String column) {
        keys.readGained();
        return Optional.ofNullable(referred.get(column.toLowerCase(Locale.ROOT)));
    }

    /**
     * @param column a column, table.column
     * @return the most characters it holds, if it is a text column
     */
    public OptionalInt mostCharacters(final String column) {
        lengths.readGained();
        final Integer most = characters.get(column.toLowerCase(Locale.ROOT));
        return most == null ? OptionalInt.empty() : OptionalInt.of(most);
    }

    private void addKeys(final String lines) {
        each(lines, key -> referred.put(named(key, "table", "column"), named(key, "refers_to", "refers_to_column")));
    }

    private void addLengths(final String lines) {
        each(lines, column -> characters.put(named(column, "table", "column"),
                Values.number(column, "most_characters", Integer.MAX_VALUE)));
    }

    private static void each(final String lines, final Consumer<Map<?, ?>> line) {
        Arrays.stream(lines.split("\n"))
                .filter(each -> !each.trim().isEmpty())
                .forEach(each -> line.accept((Map<?, ?>) JsonText.parse(each)));
    }

    private static String named(final Map<?, ?> line, final String table, final String column) {
        return (Values.text(line, table, "") + "." + Values.text(line, column, "")).toLowerCase(Locale.ROOT);
    }

    // A log read again when its file has grown; none for facts read from text
    private static final class Log {

        private final File file;
        private final GrowingFile growing;
        private final Consumer<String> added;
        private long readAt = -1;

        Log(final File file, final Consumer<String> added) {
            this.file = file;
            this.growing = file == null ? null : new GrowingFile(file);
            this.added = added;
        }

        void readGained() {
            if (growing != null && file.length() != readAt) {
                readAt = file.length();
                try {
                    added.accept(growing.gained());
                } catch (IOException unread) {
                    throw new UncheckedIOException(unread);
                }
            }
        }
    }
}
