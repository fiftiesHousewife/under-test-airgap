package io.github.fiftieshousewife.airgap.localstart.secondstart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import java.util.stream.Collectors;

// What differs between two starts' rows, for each table of the first: a table that holds as many rows at both starts
// starts alike, and each column whose values differ between them, compared as a whole and in any order, is set afresh
// at each start, as a clock's time or a number counted from the start is. A table missing from the second, or holding
// another number of rows there, doesn't start alike, and none of its columns are named.
final class ColumnsSetAtStart {

    static final String COLUMNS = "set_at_start";
    static final String ALIKE = "starts_alike";
    private static final String NULL = "\u0000null";

    private ColumnsSetAtStart() {
    }

    // For each table, <database>/<table>: its columns set at start and whether it starts alike
    static Map<String, Map<String, Object>> between(final Map<String, List<Map<String, String>>> first,
            final Map<String, List<Map<String, String>>> second) {
        final Map<String, Map<String, Object>> tables = new LinkedHashMap<>();
        first.forEach((table, rows) -> {
            final List<Map<String, String>> again = second.get(table);
            final boolean alike = again != null && again.size() == rows.size();
            final Map<String, Object> found = new LinkedHashMap<>();
            found.put(COLUMNS, alike ? differing(rows, again) : Collections.emptyList());
            found.put(ALIKE, alike);
            tables.put(table, found);
        });
        return tables;
    }

    private static List<String> differing(final List<Map<String, String>> rows,
            final List<Map<String, String>> again) {
        final TreeSet<String> columns = new TreeSet<>();
        rows.forEach(row -> columns.addAll(row.keySet()));
        again.forEach(row -> columns.addAll(row.keySet()));
        return columns.stream().filter(column -> !valuesOf(rows, column).equals(valuesOf(again, column)))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private static List<String> valuesOf(final List<Map<String, String>> rows, final String column) {
        return rows.stream().map(row -> Objects.toString(row.get(column), NULL)).sorted()
                .collect(Collectors.toList());
    }
}
