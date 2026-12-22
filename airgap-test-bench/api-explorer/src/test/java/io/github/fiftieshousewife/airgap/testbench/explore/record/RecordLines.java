package io.github.fiftieshousewife.airgap.testbench.explore.record;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

// SQL record lines, as the agent writes them in a test bench run, for a lookup of an active client by its id, the
// status written in the statement as a literal and the id bound, that finds no row; and the line naming the code that
// ran it
public final class RecordLines {

    private static final String ID = "0123456789abcdef";

    private RecordLines() {
    }

    public static String activeClientLookup(final String marker) {
        final Map<String, Object> statement = line("statement");
        statement.put("sql", "SELECT id FROM m_client WHERE status = ? AND id = ?");
        statement.put("placeholders", Arrays.asList("string", "param"));
        final Map<String, Object> values = line("values");
        values.put("values", Collections.singletonList(value(1, marker)));
        values.put("literals", Collections.singletonList(value(1, "ACTIVE")));
        final Map<String, Object> rows = line("rows");
        rows.put("rows", 0);
        rows.put("whole", true);
        return String.join("\n", JsonWriting.of(statement), JsonWriting.of(values), JsonWriting.of(rows));
    }

    public static String ranBy(final String caller) {
        final Map<String, Object> ran = line("ran");
        ran.put("caller", caller);
        return JsonWriting.of(ran);
    }

    private static Map<String, Object> line(final String kind) {
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("line", kind);
        line.put("id", ID);
        line.put("thread", "http-1");
        return line;
    }

    private static Map<String, Object> value(final int position, final String value) {
        final Map<String, Object> each = new LinkedHashMap<>();
        each.put("position", position);
        each.put("value", value);
        return each;
    }
}
