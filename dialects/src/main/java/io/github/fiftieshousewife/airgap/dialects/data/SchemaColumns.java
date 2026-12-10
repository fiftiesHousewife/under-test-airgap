package io.github.fiftieshousewife.airgap.dialects.data;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.SqlFile;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * The columns of a stand-in database the explorer needs, as its schema is once the application has started, each
 * written once beside the data's log: each foreign key column, with the table and column it refers to and whether it
 * may be null, as {@code <report>-foreign-keys.jsonl}, for the explorer to order the rows it makes; and each text
 * column's most characters, as {@code <report>-columns.jsonl}, for the values it sends to fit.
 */
public final class SchemaColumns {

    private static final String DATA_LOG_ENDING = "-data.jsonl";

    private SchemaColumns() {
    }

    /**
     * Writes the database's foreign key columns and text columns beside the data's log, a line each.
     *
     * @param database the database, opened beneath the dialect
     * @param name the database's name, written with each line
     * @param log the data's log, {@code <report>-data.jsonl}
     * @return the log of the states at the run's start, which the caller writes next
     * @throws Exception what H2 throws, or the file system
     */
    public static File loggedBeside(final Database database, final String name, final File log) throws Exception {
        write(lines(database.rows(SqlFile.of("schema-columns-key-columns"), 5), name), beside(log));
        write(lengths(database.rows(SqlFile.of("schema-columns-text-columns"), 3), name), lengthsBeside(log));
        write(made(database.rows(SqlFile.of("made-columns"), 3), name), madeBeside(log));
        return DataFolder.startOf(log);
    }

    /**
     * @param log the data's log, {@code <report>-data.jsonl}
     * @return the log of the foreign key columns beside it, {@code <report>-foreign-keys.jsonl}
     */
    public static File beside(final File log) {
        return besideAs(log, "-foreign-keys");
    }

    /**
     * @param log the data's log, {@code <report>-data.jsonl}
     * @return the log of the text columns beside it, {@code <report>-columns.jsonl}
     */
    public static File lengthsBeside(final File log) {
        return besideAs(log, "-columns");
    }

    /**
     * @param log the data's log, {@code <report>-data.jsonl}
     * @return the log of the columns whose values the database or the clock makes beside it,
     *     {@code <report>-made-columns.jsonl}
     */
    public static File madeBeside(final File log) {
        return besideAs(log, "-made-columns");
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Beside the agent's report, from its settings")
    private static File besideAs(final File log, final String ending) {
        final String path = log.getPath();
        return new File(path.endsWith(DATA_LOG_ENDING)
                ? path.substring(0, path.length() - DATA_LOG_ENDING.length()) + ending + ".jsonl" : path + ending);
    }

    static String lines(final List<String[]> keys, final String name) {
        final StringBuilder lines = new StringBuilder();
        keys.forEach(key -> lines.append("{\"database\":\"").append(name).append("\",\"table\":\"").append(key[0])
                .append("\",\"column\":\"").append(key[1]).append("\",\"refers_to\":\"").append(key[2])
                .append("\",\"refers_to_column\":\"").append(key[3]).append("\",\"nullable\":")
                .append("YES".equals(key[4])).append("}\n"));
        return lines.toString();
    }

    static String lengths(final List<String[]> columns, final String name) {
        final StringBuilder lines = new StringBuilder();
        columns.forEach(column -> lines.append("{\"database\":\"").append(name).append("\",\"table\":\"")
                .append(column[0]).append("\",\"column\":\"").append(column[1]).append("\",\"most_characters\":")
                .append(column[2]).append("}\n"));
        return lines.toString();
    }

    static String made(final List<String[]> columns, final String name) {
        final StringBuilder lines = new StringBuilder();
        columns.forEach(column -> lines.append(String.format(Locale.ROOT,
                "{\"database\":\"%s\",\"table\":\"%s\",\"column\":\"%s\",\"made\":\"%s\"}%n", name,
                column[0], column[1], column[2])));
        return lines.toString();
    }

    private static void write(final String lines, final File file) throws IOException {
        try (OutputStream out = new FileOutputStream(file, true)) {
            out.write(lines.getBytes(StandardCharsets.UTF_8));
        }
    }
}
