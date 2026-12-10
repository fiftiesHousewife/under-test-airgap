package io.github.fiftieshousewife.airgap.dialects.data;

import java.util.List;
import java.util.stream.Collectors;

// A table's primary key, for matching the rows of its copy of kept versions, k, to the table's, t: with an index on
// the key in the copy, H2 finds a row's versions by its key, so keeping a table's new versions takes time in step with
// the table, not with the table times the versions kept. With H2's own catalog, beneath the dialect
final class PrimaryKey {

    private static final String KEY = "SELECT k.COLUMN_NAME FROM INFORMATION_SCHEMA.KEY_COLUMN_USAGE k"
            + " JOIN INFORMATION_SCHEMA.TABLE_CONSTRAINTS c ON c.CONSTRAINT_SCHEMA = k.CONSTRAINT_SCHEMA"
            + " AND c.CONSTRAINT_NAME = k.CONSTRAINT_NAME WHERE c.CONSTRAINT_TYPE = 'PRIMARY KEY'"
            + " AND k.TABLE_NAME = ? AND k.TABLE_SCHEMA = ? ORDER BY k.ORDINAL_POSITION";

    private final List<String> columns;

    private PrimaryKey(final List<String> columns) {
        this.columns = columns;
    }

    static PrimaryKey of(final Database database, final String schema, final String table) throws Exception {
        return new PrimaryKey(database.rows(KEY, 1, table, schema).stream().map(row -> quoted(row[0]))
                .collect(Collectors.toList()));
    }

    boolean isMissing() {
        return columns.isEmpty();
    }

    // The key's columns, for an index on them
    String names() {
        return String.join(", ", columns);
    }

    // Each key column of k equal to t's, then AND, so the condition after it is only tried on the row with the key
    String matched() {
        return columns.stream().map(column -> "k." + column + " = t." + column + " AND ").collect(Collectors.joining());
    }

    private static String quoted(final String name) {
        return '"' + name.replace("\"", "\"\"") + '"';
    }
}
