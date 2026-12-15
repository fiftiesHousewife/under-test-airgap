package io.github.fiftieshousewife.airgap.testbench.secondstart;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.files.JsonLines;
import io.github.fiftieshousewife.airgap.testbench.files.TextFiles;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * What the second start found, kept in {@code <report>-tables.json} beside the explorer's start log: each table's
 * columns set at each start and whether it starts alike; and the start states the generated tests check, from it.
 */
public final class StartChecks {

    private static final String TABLES = "-tables.json";

    private StartChecks() {
    }

    /**
     * @param folder the loop's folder, or the folder the behaviours are kept in
     * @return the log of each table's state at the explorer's start, {@code <report>-data-start.jsonl}; null if none
     */
    public static File startLogIn(final File folder) {
        final File[] logs = folder.listFiles(file -> file.getName().endsWith(StartRows.START_LOG));
        return logs == null || logs.length == 0 ? null : logs[0];
    }

    /**
     * @param folder the loop's folder
     * @return each table's state at the explorer's start, {@code <database>/<table>@<ranges>}, of every database the
     *     run opened; none if it kept no start log
     * @throws IOException if the log can't be read
     */
    public static List<String> openedIn(final File folder) throws IOException {
        final File startLog = startLogIn(folder);
        return startLog == null ? Collections.<String>emptyList() : JsonLines.texts(startLog, "data");
    }

    /**
     * @param folder the loop's folder
     * @return each table's state at the explorer's start that the tests check (see {@link #checked}); none if it kept
     *     no start log
     * @throws IOException if the log can't be read
     */
    public static List<String> checkedIn(final File folder) throws IOException {
        final File startLog = startLogIn(folder);
        return startLog == null ? Collections.<String>emptyList() : checked(startLog, openedIn(folder));
    }

    /**
     * The start states a generated test checks: but for each table that doesn't start alike, and each with the
     * columns set at each start after a semicolon, {@code <database>/<table>@<ranges>;<column>,<column>}.
     *
     * @param startLog the explorer's start log, with {@code <report>-tables.json} beside it
     * @param start each table's state at the explorer's start, {@code <database>/<table>@<ranges>}
     * @return the states to check
     * @throws IOException if the tables' file can't be read
     */
    public static List<String> checked(final File startLog, final List<String> start) throws IOException {
        final Map<String, Map<?, ?>> found = new LinkedHashMap<>();
        tablesIn(tablesOf(startLog)).forEach(table -> found.put(nameOf(table), table));
        return start.stream().filter(state -> !Boolean.FALSE.equals(tableIn(found, state).get(ColumnsSetAtStart.ALIKE)))
                .map(state -> withColumnsLeftOut(state, Values.texts(tableIn(found, state), ColumnsSetAtStart.COLUMNS)))
                .collect(Collectors.toList());
    }

    private static Map<?, ?> tableIn(final Map<String, Map<?, ?>> found, final String state) {
        return found.getOrDefault(state.substring(0, state.indexOf('@')), Collections.emptyMap());
    }

    private static String withColumnsLeftOut(final String state, final List<String> columns) {
        return columns.isEmpty() ? state : state + ";" + String.join(",", columns);
    }

    // Each table's columns set at start, and whether it starts alike, added to the tables' file; the console's rows
    static List<String> write(final File first, final File second) throws IOException {
        if (!second.isFile()) {
            return Collections.singletonList("The second start kept no tables: the start check compares every column");
        }
        final Map<String, Map<String, Object>> found = ColumnsSetAtStart.between(StartRows.of(first),
                StartRows.of(second));
        final File file = tablesOf(first);
        final List<Map<String, Object>> tables = tablesIn(file).stream().map(table -> {
            final Map<String, Object> added = new LinkedHashMap<>();
            table.forEach((key, value) -> added.put(String.valueOf(key), value));
            added.putAll(found.getOrDefault(nameOf(table), Collections.<String, Object>emptyMap()));
            return added;
        }).collect(Collectors.toList());
        if (!tables.isEmpty()) {
            TextFiles.write(file, JsonWriting.of(Collections.singletonMap("tables", tables)) + "\n");
        }
        return rowsOf(found.values());
    }

    // The tables in the file, each as written; none if there is no file
    private static List<Map<?, ?>> tablesIn(final File file) throws IOException {
        final List<Map<?, ?>> tables = new ArrayList<>();
        if (file.isFile()) {
            Values.list(Values.object(JsonText.parse(TextFiles.read(file)), file.getName()), "tables")
                    .forEach(table -> tables.add((Map<?, ?>) table));
        }
        return tables;
    }

    private static String nameOf(final Map<?, ?> table) {
        return table.get("database") + "/" + table.get("table");
    }

    private static List<String> rowsOf(final Collection<Map<String, Object>> found) {
        final long columns = found.stream().mapToLong(table -> ((List<?>) table.get(ColumnsSetAtStart.COLUMNS)).size())
                .sum();
        final long otherwise = found.stream().filter(table -> Boolean.FALSE.equals(table.get(ColumnsSetAtStart.ALIKE)))
                .count();
        return Collections.singletonList("A second start: " + columns + " columns set at each start left out of the"
                + " start check, " + otherwise + " tables starting otherwise not checked");
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Beside the start's log the loop names")
    private static File tablesOf(final File startLog) {
        final String path = startLog.getPath();
        return new File(path.substring(0, path.length() - StartRows.START_LOG.length()) + TABLES);
    }
}
