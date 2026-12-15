package io.github.fiftieshousewife.airgap.testbench.behaviourtests.written;

import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The rows each kept behaviour's request inserted, updated and deleted, which its test checks: each table it wrote,
 * from the versions of its rows the request met to those the next request to meet it found (see RowsAfter), with the
 * columns a test's run fills afresh left out (see ColumnsLeftOut). A table whose versions before the request weren't
 * kept is left unchecked. A behaviour holds them under {@link #KEY}, each with its table, its change and its columns.
 */
public final class RowsWritten {

    public static final String KEY = "rows_written";
    static final String TABLE = "table";
    static final String CHANGE = "change";
    static final String COLUMNS = "columns";

    private final ColumnsLeftOut leftOut;
    private final SavedRows saved;

    private RowsWritten(final File kept) {
        this.leftOut = ColumnsLeftOut.in(kept);
        this.saved = new SavedRows(kept);
    }

    /**
     * @param grouped the kept behaviours, each holding the states its written tables were in after it, under
     *     {@code after}
     * @param kept the loop's folder
     * @param after the name under which each behaviour holds those states
     */
    @SuppressWarnings("unchecked")
    public static void addTo(final Collection<List<Map<?, ?>>> grouped, final File kept, final String after) {
        final RowsWritten written = new RowsWritten(kept);
        grouped.stream().flatMap(List::stream).forEach(behaviour -> ((Map<Object, Object>) behaviour)
                .put(KEY, written.of(behaviour, Values.texts(behaviour, after))));
    }

    /**
     * Writes each row's table by its name alone, {@code label} for {@code shop/label}, when the run opened one
     * database, so a test reads as the application's own code does; the stand-in finds the table in the one database
     * it has.
     *
     * @param grouped the kept behaviours, each holding its rows written
     * @param opened each table's state at the explorer's start, {@code <database>/<table>@<ranges>}, of every database
     *     the run opened
     */
    @SuppressWarnings("unchecked")
    public static void namedByTableAlone(final Collection<List<Map<?, ?>>> grouped, final Collection<String> opened) {
        final Set<String> databases = opened.stream().map(state -> state.substring(0, state.indexOf('/')))
                .collect(Collectors.toSet());
        if (databases.size() != 1) {
            return;
        }
        grouped.stream().flatMap(List::stream).map(behaviour -> behaviour.get(KEY)).filter(List.class::isInstance)
                .flatMap(rows -> ((List<Map<Object, Object>>) rows).stream())
                .forEach(row -> row.compute(TABLE, (ignored, table) -> String.valueOf(table)
                        .substring(String.valueOf(table).indexOf('/') + 1)));
    }

    /**
     * @param behaviour a kept behaviour
     * @return the rows it wrote, each holding its table, inserted, updated or deleted, and its columns
     */
    @SuppressWarnings("unchecked")
    public static List<Map<?, ?>> of(final Map<?, ?> behaviour) {
        final Object rows = behaviour.get(KEY);
        return rows instanceof List ? (List<Map<?, ?>>) rows : Collections.emptyList();
    }

    /**
     * @param behaviour a kept behaviour
     * @return each table it wrote a row in, by the change: inserted, updated or deleted
     */
    public static Map<String, Set<String>> tablesByChange(final Map<?, ?> behaviour) {
        final Map<String, Set<String>> tables = new LinkedHashMap<>();
        of(behaviour).forEach(row -> tables.computeIfAbsent(String.valueOf(row.get(CHANGE)),
                ignoredChange -> new LinkedHashSet<>()).add(String.valueOf(row.get(TABLE))));
        return tables;
    }

    /**
     * @param behaviour a kept behaviour
     * @return each table it wrote a row in, once
     */
    public static List<String> tablesWrittenBy(final Map<?, ?> behaviour) {
        return of(behaviour).stream().map(row -> String.valueOf(row.get(TABLE))).distinct()
                .collect(Collectors.toList());
    }

    private List<Map<String, Object>> of(final Map<?, ?> behaviour, final List<String> afterStates) {
        final List<String> met = Values.texts(behaviour, "data");
        return afterStates.stream().flatMap(after -> {
            final String table = after.substring(0, after.indexOf('@'));
            return met.stream().filter(state -> state.startsWith(table + "@")).findFirst()
                    .map(before -> new TableChanges(table, saved.of(table), leftOut)
                            .between(Versions.of(before), Versions.of(after)).stream())
                    .orElseGet(Stream::empty);
        }).collect(Collectors.toList());
    }

    // One row written: its table, inserted, updated or deleted, and its columns
    static Map<String, Object> row(final String table, final String change, final Map<String, ?> columns) {
        final Map<String, Object> row = new LinkedHashMap<>();
        row.put(TABLE, table);
        row.put(CHANGE, change);
        row.put(COLUMNS, columns);
        return row;
    }
}
