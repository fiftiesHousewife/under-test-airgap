package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// The values rows hold, by column, named table.column with no schema: each value the application read from a row, had
// generated as a key or bound into a column an insert wrote, the last few a column held, newest first. A parameter
// looked up by a column is sent these, so it names a row that exists, the row made last first. A value in a column
// with no table named, and an empty value, are not kept.
final class RowValues {

    private static final int KEPT = 16;
    private final Map<String, Set<String>> byColumn = new HashMap<>();

    void noted(final Got got, final String written) {
        got.getValues().stream().filter(each -> each.getText() != null)
                .forEach(each -> keep(ValueOrigins.columnOf(got, each, written), each.getText()));
    }

    // A value an insert bound into the column
    void inserted(final Column column, final String value) {
        if ("value".equals(column.getHow()) && "insert".equals(column.getKind())) {
            keep(column.getName(), value);
        }
    }

    private void keep(final String column, final String value) {
        if (column.indexOf('.') <= 0 || value.isEmpty()) {
            return;
        }
        final Set<String> values = byColumn.computeIfAbsent(plain(column), name -> new LinkedHashSet<>());
        values.remove(value);
        values.add(value);
        if (values.size() > KEPT) {
            values.remove(values.iterator().next());
        }
    }

    List<String> of(final String column) {
        final List<String> values = new ArrayList<>(byColumn.getOrDefault(plain(column), Collections.emptySet()));
        Collections.reverse(values);
        return values;
    }

    // The column as table.column, any schema before the table left off
    private static String plain(final String column) {
        final int dot = column.lastIndexOf('.', column.lastIndexOf('.') - 1);
        return column.substring(dot + 1);
    }
}
