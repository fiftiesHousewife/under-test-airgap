package io.github.fiftieshousewife.airgap.testbench.explore.lending.shared;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

// The lines the agent writes in its SQL record as a request's statements run: each statement once, then for each run
// the values bound and the rows read, or the count updated and the key an insert generated
public final class LendingRecord {
    private static final Pattern ONE_COLUMN = Pattern.compile(".*\\((\\w+)\\).*");
    private static final Pattern LOOKED_UP_BY = Pattern.compile(".*WHERE (\\w+) = \\?");
    private static final Pattern INSERTED = Pattern.compile("INSERT INTO (\\w+) .*");

    private final Path record;
    private final Set<String> written = new HashSet<>();
    private final ComparisonRecord compared;

    public LendingRecord(final Path record) {
        this.record = record;
        this.compared = new ComparisonRecord(record);
    }

    // Where the code's comparisons on the request being served are written
    @SuppressFBWarnings(value = "EI_EXPOSE_REP", justification = "The record every create writes its comparisons to")
    public ComparisonRecord comparisons() {
        return compared;
    }

    // The folder the record is written in, the run's folder, where the local profile is too
    public Path folder() {
        return record.getParent();
    }

    public void query(final String sql, final List<Object> values, final List<Map<String, Object>> found)
            throws IOException {
        ran(sql, line("values", sql, "how", "executeQuery", "values", bound(values)));
        final Map<String, Object> rows = line("rows", sql, "made", "executeQuery", "rows", found.size());
        rows.put("whole", true);
        if (!found.isEmpty()) {
            rows.put("read", read(found.get(0)));
        }
        write(rows);
    }

    public void update(final String sql, final List<Object> values, final int updated) throws IOException {
        final Map<String, Object> line = line("values", sql, "how", "executeUpdate", "values", bound(values));
        line.put("updated", updated);
        ran(sql, line);
    }

    // A statement that failed with the database's error code, as an INSERT that broke a unique key does
    public void failed(final String sql, final List<Object> values, final int code) throws IOException {
        final Map<String, Object> line = line("values", sql, "how", "executeUpdate", "values", bound(values));
        line.put("failed", code);
        ran(sql, line);
    }

    // The key column is the table's id, the table being the one the insert names
    public void insert(final String sql, final List<Object> values, final long key) throws IOException {
        final String keyColumn = INSERTED.matcher(sql).replaceAll("$1.id");
        update(sql, values, 1);
        final Map<String, Object> rows = line("rows", sql, "made", "getGeneratedKeys", "rows", 1);
        rows.put("whole", true);
        rows.put("read", read(Collections.singletonMap(keyColumn, key)));
        write(rows);
    }

    private void ran(final String sql, final Map<String, Object> values) throws IOException {
        if (written.add(sql)) {
            final Map<String, Object> statement = line("statement", sql, "sql", sql, "dialect", "postgresql");
            statement.put("how", "prepareStatement");
            statement.put("placeholders", Collections.nCopies((int) sql.chars().filter(each -> each == '?').count(),
                    "param"));
            statement.put("via", "jdbc");
            statement.put("run", "test-bench");
            write(statement);
        }
        final Map<String, Object> ran = line("ran", sql);
        ran.put("request", true);
        write(ran);
        write(values);
    }

    private static Map<String, Object> line(final String kind, final String sql, final Object... pairs) {
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("line", kind);
        line.put("id", Integer.toHexString(sql.hashCode()));
        if (!"statement".equals(kind)) {
            line.put("thread", "http-1");
        }
        IntStream.range(0, pairs.length / 2).forEach(pair -> line.put((String) pairs[2 * pair], pairs[2 * pair + 1]));
        return line;
    }

    private static List<Map<String, Object>> bound(final List<Object> values) {
        return IntStream.range(0, values.size()).mapToObj(index -> typed("position", index + 1, values.get(index)))
                .collect(Collectors.toList());
    }

    private static List<Map<String, Object>> read(final Map<String, Object> row) {
        return new ArrayList<>(row.entrySet()).stream().map(column -> typed("column", column.getKey(),
                column.getValue())).collect(Collectors.toList());
    }

    private static Map<String, Object> typed(final String name, final Object of, final Object value) {
        final Map<String, Object> typed = new LinkedHashMap<>();
        typed.put(name, of);
        if (value != null) {
            typed.put("type", value instanceof Number ? "Long" : "String");
            typed.put("value", String.valueOf(value));
        }
        return typed;
    }

    private void write(final Map<String, Object> line) throws IOException {
        Files.write(record, String.format(Locale.ROOT, "%s%n", JsonWriting.of(line)).getBytes(StandardCharsets.UTF_8),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    // The one column an insert names
    public static String insertedColumn(final String sql) {
        return ONE_COLUMN.matcher(sql).replaceAll("$1");
    }

    // The column a query looks its row up by
    public static String lookedUpBy(final String sql) {
        return LOOKED_UP_BY.matcher(sql).replaceAll("$1");
    }
}
