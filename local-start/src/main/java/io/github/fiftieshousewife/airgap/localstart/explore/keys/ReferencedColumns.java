package io.github.fiftieshousewife.airgap.localstart.explore.keys;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The column each foreign key column refers to, each named table.column in lower case with no schema, as the SQL
 * record's mapping names columns. Read from the stand-in's log of the keys, written beside the SQL record as each
 * stand-in database's tables are first written out.
 */
public final class ReferencedColumns {

    private final Map<String, String> byColumn = new HashMap<>();

    private ReferencedColumns() {
    }

    /**
     * @param record the SQL record, calls-sql.jsonl, its log of keys calls-foreign-keys.jsonl beside it
     * @return the keys it holds, none if it isn't there
     * @throws IOException if it can't be read
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Beside the SQL record the loop names")
    public static ReferencedColumns beside(final File record) throws IOException {
        final File log = new File(record.getParentFile(),
                record.getName().replace("-sql.jsonl", "-foreign-keys.jsonl"));
        return read(log.isFile() && !log.equals(record)
                ? new String(Files.readAllBytes(log.toPath()), StandardCharsets.UTF_8) : "");
    }

    /**
     * @param lines the log's lines, one key column each
     * @return the keys they hold
     */
    public static ReferencedColumns read(final String lines) {
        final ReferencedColumns keys = new ReferencedColumns();
        for (final String line : lines.split("\n")) {
            if (!line.trim().isEmpty()) {
                final Map<?, ?> key = (Map<?, ?>) JsonText.parse(line);
                keys.byColumn.put(named(Values.text(key, "table", ""), Values.text(key, "column", "")),
                        named(Values.text(key, "refers_to", ""), Values.text(key, "refers_to_column", "")));
            }
        }
        return keys;
    }

    /**
     * @param column a column, table.column
     * @return the column it refers to, if it is a foreign key's
     */
    public Optional<String> of(final String column) {
        return Optional.ofNullable(byColumn.get(column.toLowerCase(Locale.ROOT)));
    }

    private static String named(final String table, final String column) {
        return (table + "." + column).toLowerCase(Locale.ROOT);
    }
}
