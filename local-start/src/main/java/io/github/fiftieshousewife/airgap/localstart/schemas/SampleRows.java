package io.github.fiftieshousewife.airgap.localstart.schemas;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// One made-up row a table, written after the tables, so that what lists a table reads its columns from a row: an
// empty table hides the columns an application reads only from rows. Marked as made up, never the application's data;
// a key the database gives values to is left to it. Each value by its column's type: 1, 'airgap', a day in 2000,
// midnight, false, one byte; NULL for a type a person wrote that the loop doesn't know.
final class SampleRows {

    private static final Map<String, String> VALUES = new HashMap<>();

    static {
        VALUES.put("number", "1");
        VALUES.put("text", "'airgap'");
        VALUES.put("time", "'2000-01-01'");
        VALUES.put("clock", "'00:00:00'");
        VALUES.put("boolean", "FALSE");
        VALUES.put("binary", "X'00'");
    }

    private SampleRows() {
    }

    static String of(final InferredSchema schema) {
        final StringBuilder rows = new StringBuilder("\n-- airgap: a made-up row a table, so what lists a table reads"
                + " its columns; not the application's data\n");
        schema.getTables().forEach(table -> row(rows, table));
        return rows.toString();
    }

    private static void row(final StringBuilder rows, final InferredTable table) {
        final List<String> names = new ArrayList<>();
        final List<String> values = new ArrayList<>();
        for (final InferredColumn column : table.getColumns()) {
            if (!column.isIdentity()) {
                names.add(column.getName());
                values.add(VALUES.getOrDefault(SqlTypes.family(column.getType().getType()), "NULL"));
            }
        }
        if (!names.isEmpty()) {
            rows.append("INSERT INTO ").append(table.getName()).append(" (").append(String.join(", ", names))
                    .append(") VALUES (").append(String.join(", ", values)).append(");\n");
        }
    }
}
