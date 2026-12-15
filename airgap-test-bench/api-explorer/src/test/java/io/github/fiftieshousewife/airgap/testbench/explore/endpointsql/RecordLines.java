package io.github.fiftieshousewife.airgap.testbench.explore.endpointsql;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Lines of the SQL record, as the agent writes them, for the mapping's tests; every one on the thread a request ran on
final class RecordLines {

    private static final String THREAD = "http-1";

    private final StringBuilder lines = new StringBuilder();

    // A statement whose every ? the application bound
    RecordLines statement(final String id, final String sql) {
        final List<Object> kinds = new ArrayList<>();
        sql.chars().filter(each -> each == '?').forEach(ignoredEach -> kinds.add("param"));
        return line(line("statement", id).with("sql", sql).with("placeholders", kinds));
    }

    // A statement as the record shapes it, with the kind of each ?
    RecordLines shaped(final String id, final String sql, final String... kinds) {
        return line(line("statement", id).with("sql", sql).with("placeholders", Arrays.asList((Object[]) kinds)));
    }

    // Values bound to the statement, by position from 1
    RecordLines values(final String id, final String... bound) {
        return line(line("values", id).with("how", "executeQuery").with("thread", THREAD).with("values",
                byPosition(bound)));
    }

    private static List<Object> byPosition(final String... bound) {
        final List<Object> values = new ArrayList<>();
        for (int position = 1; position <= bound.length; position++) {
            values.add(new Line().with("position", position).with("type", "String")
                    .with("value", bound[position - 1]).fields);
        }
        return values;
    }

    // An update, insert or delete that failed with the error code, run with the values bound, by position from 1
    RecordLines failed(final String id, final int code, final String... bound) {
        return line(line("values", id).with("how", "executeUpdate").with("thread", THREAD).with("failed", code)
                .with("values", byPosition(bound)));
    }

    // An update, insert or delete run with no values bound, which changed this many rows
    RecordLines changed(final String id, final int rows) {
        return line(line("values", id).with("how", "executeUpdate").with("thread", THREAD).with("updated", rows));
    }

    // A result the statement gave: each read given as table.column then its value
    RecordLines rows(final String id, final String made, final String... read) {
        final List<Object> values = new ArrayList<>();
        for (int at = 0; at < read.length; at += 2) {
            values.add(new Line().with("column", read[at]).with("type", "String").with("value", read[at + 1]).fields);
        }
        return line(line("rows", id).with("made", made).with("thread", THREAD).with("rows", values.size())
                .with("whole", true).with("read", values));
    }

    String text() {
        return lines.toString();
    }

    private static Line line(final String kind, final String id) {
        return new Line().with("line", kind).with("id", id);
    }

    private RecordLines line(final Line line) {
        lines.append(JsonWriting.of(line.fields)).append('\n');
        return this;
    }

    private static final class Line {

        private final Map<String, Object> fields = new LinkedHashMap<>();

        Line with(final String name, final Object value) {
            fields.put(name, value);
            return this;
        }
    }
}
