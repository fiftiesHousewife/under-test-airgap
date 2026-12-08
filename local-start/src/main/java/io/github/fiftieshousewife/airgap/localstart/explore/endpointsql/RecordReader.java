package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

// Reads the lines of the SQL record (calls-sql.jsonl) for the mapping: each statement's SQL, kept across reads since
// the record holds it once a run; each run with its bound values; and each result read. Other lines are left out.
final class RecordReader {

    private final Map<String, String> sql = new HashMap<>();

    // The runs and results among the lines, in order
    List<Recorded> read(final String lines) {
        final List<Recorded> read = new ArrayList<>();
        for (final String line : lines.split("\n")) {
            if (!line.trim().isEmpty()) {
                recorded((Map<?, ?>) JsonText.parse(line)).ifPresent(read::add);
            }
        }
        return read;
    }

    private Optional<Recorded> recorded(final Map<?, ?> line) {
        final String kind = Values.text(line, "line", "");
        final String id = Values.text(line, "id", "");
        if ("statement".equals(kind)) {
            sql.put(id, Values.text(line, "sql", ""));
        }
        if ("values".equals(kind)) {
            return Optional.of(Ran.builder().sql(sql.getOrDefault(id, "")).thread(Values.text(line, "thread", ""))
                    .bound(each(line, "values", value -> new BoundValue(Values.number(value, "position", 0),
                            Values.text(value, "value", null)))).build());
        }
        return "rows".equals(kind) ? Optional.of(got(line, sql.getOrDefault(id, ""))) : Optional.empty();
    }

    private static Got got(final Map<?, ?> line, final String sql) {
        return Got.builder().sql(sql).thread(Values.text(line, "thread", "")).made(Values.text(line, "made", ""))
                .rows(Values.number(line, "rows", 0)).whole(Boolean.TRUE.equals(line.get("whole")))
                .values(each(line, "read", value -> new ReadValue(Values.text(value, "column", ""),
                        Values.text(value, "value", null)))).build();
    }

    private static <T> List<T> each(final Map<?, ?> line, final String name, final Function<Map<?, ?>, T> made) {
        return Values.list(line, name).stream().map(value -> made.apply((Map<?, ?>) value))
                .collect(Collectors.toList());
    }
}
