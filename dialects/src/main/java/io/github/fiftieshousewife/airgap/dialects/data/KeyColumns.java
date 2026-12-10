package io.github.fiftieshousewife.airgap.dialects.data;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Database;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Each foreign key column of a stand-in database, as its schema is once the application has started: the table, the
 * column, the table and column it refers to, and whether the column may be null. Written once, beside the data's log,
 * as {@code <report>-foreign-keys.jsonl}, for the explorer to order the rows it makes.
 */
public final class KeyColumns {

    private static final String KEY_COLUMNS = "SELECT LOWER(k.TABLE_NAME), LOWER(k.COLUMN_NAME),"
            + " LOWER(p.TABLE_NAME), LOWER(p.COLUMN_NAME), c.IS_NULLABLE"
            + " FROM INFORMATION_SCHEMA.REFERENTIAL_CONSTRAINTS r"
            + " JOIN INFORMATION_SCHEMA.KEY_COLUMN_USAGE k ON k.CONSTRAINT_SCHEMA = r.CONSTRAINT_SCHEMA"
            + " AND k.CONSTRAINT_NAME = r.CONSTRAINT_NAME"
            + " JOIN INFORMATION_SCHEMA.KEY_COLUMN_USAGE p ON p.CONSTRAINT_SCHEMA = r.UNIQUE_CONSTRAINT_SCHEMA"
            + " AND p.CONSTRAINT_NAME = r.UNIQUE_CONSTRAINT_NAME"
            + " AND p.ORDINAL_POSITION = k.POSITION_IN_UNIQUE_CONSTRAINT"
            + " JOIN INFORMATION_SCHEMA.COLUMNS c ON c.TABLE_SCHEMA = k.TABLE_SCHEMA AND c.TABLE_NAME = k.TABLE_NAME"
            + " AND c.COLUMN_NAME = k.COLUMN_NAME ORDER BY 1, 2";
    private static final String DATA_LOG_ENDING = "-data.jsonl";

    private KeyColumns() {
    }

    /**
     * Writes the database's foreign key columns beside the data's log, a line each.
     *
     * @param database the database, opened beneath the dialect
     * @param name the database's name, written with each line
     * @param log the data's log, {@code <report>-data.jsonl}
     * @return the log of the states at the run's start, which the caller writes next
     * @throws Exception what H2 throws, or the file system
     */
    public static File loggedBeside(final Database database, final String name, final File log) throws Exception {
        write(lines(database.rows(Sql.of(KEY_COLUMNS), 5), name), beside(log));
        return DataFolder.startOf(log);
    }

    /**
     * @param log the data's log, {@code <report>-data.jsonl}
     * @return the log of the foreign key columns beside it, {@code <report>-foreign-keys.jsonl}
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Beside the agent's report, from its settings")
    public static File beside(final File log) {
        final String path = log.getPath();
        return new File(path.endsWith(DATA_LOG_ENDING)
                ? path.substring(0, path.length() - DATA_LOG_ENDING.length()) + "-foreign-keys.jsonl"
                : path + "-foreign-keys");
    }

    static String lines(final List<String[]> keys, final String name) {
        final StringBuilder lines = new StringBuilder();
        keys.forEach(key -> lines.append("{\"database\":\"").append(name).append("\",\"table\":\"").append(key[0])
                .append("\",\"column\":\"").append(key[1]).append("\",\"refers_to\":\"").append(key[2])
                .append("\",\"refers_to_column\":\"").append(key[3]).append("\",\"nullable\":")
                .append("YES".equals(key[4])).append("}\n"));
        return lines.toString();
    }

    private static void write(final String lines, final File file) throws IOException {
        try (OutputStream out = new FileOutputStream(file, true)) {
            out.write(lines.getBytes(StandardCharsets.UTF_8));
        }
    }
}
