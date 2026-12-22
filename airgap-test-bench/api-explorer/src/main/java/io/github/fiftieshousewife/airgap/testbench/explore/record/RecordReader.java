package io.github.fiftieshousewife.airgap.testbench.explore.record;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Reads the lines of the SQL record (calls-sql.jsonl) for the mapping: each statement's SQL, kept across reads since
 * the record holds it once a run; each run with its bound values; and each result read. Other lines are left out.
 * A statement's SQL is its shape, each literal a ? too, so a value bound at a position is moved to the ? the
 * application bound it to; a shape that holds fewer of those than were bound, as when an IN list is made one ?, maps
 * none of its values.
 */
public final class RecordReader {

    /**
     * A line of the SQL record the mapping reads: a statement run with the values bound to it, or a result it read.
     */
    public interface Recorded {

        String getSql();

        String getThread();
    }

    private static final String STATEMENT = "\"line\":\"statement\"";
    private final Map<String, String> sql = new HashMap<>();
    private final Map<String, List<Integer>> bindable = new HashMap<>();
    private final Map<String, Integer> lists = new HashMap<>();
    private final Map<String, String> callers = new HashMap<>();

    /** @param line a line of the record, read only if it holds a statement's SQL, which later lines refer to by id */
    public void readStatement(final String line) {
        if (line.contains(STATEMENT)) {
            recorded((Map<?, ?>) JsonText.parse(line));
        }
    }

    /** @param lines lines of the record @return the runs and results among them, in order */
    public List<Recorded> read(final String lines) {
        return Arrays.stream(lines.split("\n"))
                .filter(line -> !line.trim().isEmpty())
                .map(line -> recorded((Map<?, ?>) JsonText.parse(line)))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.toList());
    }

    private Optional<Recorded> recorded(final Map<?, ?> line) {
        final String kind = Values.text(line, "line", "");
        final String id = Values.text(line, "id", "");
        if ("statement".equals(kind)) {
            sql.put(id, Values.text(line, "sql", ""));
            bindable.put(id, boundAt(Values.list(line, "placeholders")));
            lists.put(id, ShapeLists.boundListAt(Values.text(line, "sql", ""), Values.list(line, "placeholders")));
        }
        if ("ran".equals(kind)) {
            callers.put(Values.text(line, "thread", ""), Values.text(line, "caller", ""));
        }
        if ("values".equals(kind)) {
            return Optional.of(ran(line, id));
        }
        return "rows".equals(kind) ? Optional.of(got(line, sqlOf(id), callerOn(line))) : Optional.empty();
    }

    private Ran ran(final Map<?, ?> line, final String id) {
        return Ran.builder().sql(sqlOf(id)).thread(Values.text(line, "thread", "")).caller(callerOn(line))
                .updated(line.containsKey("updated") ? Values.number(line, "updated", 0) : null)
                .failed(Values.number(line, "failed", 0))
                .bound(withLiterals(inShape(id, each(line, "values", value -> new BoundValue(Values.number(value,
                        "position", 0), Values.text(value, "value", null)))), line)).build();
    }

    // The code that ran the statement last on the line's thread, as its ran line names it; empty where none does
    private String callerOn(final Map<?, ?> line) {
        return callers.getOrDefault(Values.text(line, "thread", ""), "");
    }

    private String sqlOf(final String id) {
        return sql.getOrDefault(id, "");
    }

    // The position in the shape of each ? the application bound, from 1
    private static List<Integer> boundAt(final List<?> kinds) {
        final List<Integer> positions = new ArrayList<>();
        for (int at = 0; at < kinds.size(); at++) {
            if ("param".equals(kinds.get(at))) {
                positions.add(at + 1);
            }
        }
        return positions;
    }

    // Each value at its place in the shape; the values a list took past the shape's placeholders all at the list's
    // place; none if more values were bound than the shape holds and it holds no one list they could have taken
    private List<BoundValue> inShape(final String id, final List<BoundValue> bound) {
        final List<Integer> positions = bindable.get(id);
        if (positions == null) {
            return Collections.emptyList();
        }
        final int extra = Math.max(0, bound.stream().mapToInt(BoundValue::getPosition).max().orElse(0)
                - positions.size());
        final int list = lists.getOrDefault(id, ShapeLists.NONE);
        if (extra > 0 && list == ShapeLists.NONE) {
            return Collections.emptyList();
        }
        return bound.stream().map(each -> new BoundValue(positions.get(ShapeLists.shaped(each.getPosition() - 1,
                list, extra)), each.getText())).collect(Collectors.toList());
    }

    // The values bound, with the value of each literal the shape made a placeholder, already at its place in it
    private static List<BoundValue> withLiterals(final List<BoundValue> bound, final Map<?, ?> line) {
        final List<BoundValue> all = new ArrayList<>(bound);
        all.addAll(each(line, "literals", value -> new BoundValue(Values.number(value, "position", 0),
                Values.text(value, "value", null))));
        return all;
    }

    private static Got got(final Map<?, ?> line, final String sql, final String caller) {
        return Got.builder().sql(sql).thread(Values.text(line, "thread", "")).caller(caller)
                .made(Values.text(line, "made", ""))
                .rows(Values.number(line, "rows", 0)).whole(Boolean.TRUE.equals(line.get("whole")))
                .values(each(line, "read", value -> new ReadValue(Values.text(value, "column", ""),
                        Values.text(value, "value", null)))).build();
    }

    private static <T> List<T> each(final Map<?, ?> line, final String name, final Function<Map<?, ?>, T> made) {
        return Values.list(line, name).stream().map(value -> made.apply((Map<?, ?>) value))
                .collect(Collectors.toList());
    }
}
