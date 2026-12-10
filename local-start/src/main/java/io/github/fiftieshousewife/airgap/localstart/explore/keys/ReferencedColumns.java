package io.github.fiftieshousewife.airgap.localstart.explore.keys;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.record.GrowingFile;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The column each foreign key column refers to, each named table.column in lower case with no schema, as the SQL
 * record's mapping names columns. Read from the stand-in's log of the keys beside the SQL record, as it grows: the
 * stand-in writes it as it first writes out each database's tables, which may be after the explorer starts.
 */
public final class ReferencedColumns {

    private final Map<String, String> byColumn = new HashMap<>();
    private final File file;
    private final GrowingFile log;
    private long readAt = -1;

    private ReferencedColumns(final File file) {
        this.file = file;
        this.log = file == null ? null : new GrowingFile(file);
    }

    /**
     * @param record the SQL record, calls-sql.jsonl, its log of keys calls-foreign-keys.jsonl beside it
     * @return the keys it holds, read again each time the log grows
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Beside the SQL record the loop names")
    public static ReferencedColumns beside(final File record) {
        return new ReferencedColumns(new File(record.getAbsoluteFile().getParentFile(),
                record.getName().replace("-sql.jsonl", "-foreign-keys.jsonl")));
    }

    /**
     * @param lines the log's lines, one key column each
     * @return the keys they hold
     */
    public static ReferencedColumns read(final String lines) {
        final ReferencedColumns keys = new ReferencedColumns(null);
        keys.add(lines);
        return keys;
    }

    /**
     * @param column a column, table.column
     * @return the column it refers to, if it is a foreign key's
     */
    public Optional<String> of(final String column) {
        if (log != null && file.length() != readAt) {
            readAt = file.length();
            try {
                add(log.gained());
            } catch (IOException unread) {
                throw new UncheckedIOException(unread);
            }
        }
        return Optional.ofNullable(byColumn.get(column.toLowerCase(Locale.ROOT)));
    }

    private void add(final String lines) {
        for (final String line : lines.split("\n")) {
            if (!line.trim().isEmpty()) {
                final Map<?, ?> key = (Map<?, ?>) JsonText.parse(line);
                byColumn.put(named(Values.text(key, "table", ""), Values.text(key, "column", "")),
                        named(Values.text(key, "refers_to", ""), Values.text(key, "refers_to_column", "")));
            }
        }
    }

    private static String named(final String table, final String column) {
        return (table + "." + column).toLowerCase(Locale.ROOT);
    }
}
