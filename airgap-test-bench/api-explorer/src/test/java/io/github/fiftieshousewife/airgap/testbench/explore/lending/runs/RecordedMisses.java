package io.github.fiftieshousewife.airgap.testbench.explore.lending.runs;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// The values the small lending API looked up in a table and found no row for, read from its SQL record
final class RecordedMisses {

    private final String table;
    private final Set<Object> statements = new HashSet<>();
    private final Map<Object, String> lastValue = new HashMap<>();
    private final List<String> misses = new ArrayList<>();

    private RecordedMisses(final String table) {
        this.table = table;
    }

    static List<String> in(final Path record, final String table) throws IOException {
        final RecordedMisses read = new RecordedMisses(table);
        for (final String text : Files.readAllLines(record, StandardCharsets.UTF_8)) {
            read.line((Map<?, ?>) JsonText.parse(text));
        }
        return read.misses;
    }

    private void line(final Map<?, ?> line) {
        final Object id = line.get("id");
        final Object kind = line.get("line");
        if ("statement".equals(kind) && String.valueOf(line.get("sql")).contains("FROM " + table)) {
            statements.add(id);
        } else if (statements.contains(id)) {
            ofStatement(id, kind, line);
        }
    }

    private void ofStatement(final Object id, final Object kind, final Map<?, ?> line) {
        if ("values".equals(kind)) {
            final List<?> values = (List<?>) line.get("values");
            lastValue.put(id, values.isEmpty() ? null : String.valueOf(((Map<?, ?>) values.get(0)).get("value")));
        } else if ("rows".equals(kind) && ((Number) line.get("rows")).intValue() == 0) {
            misses.add(lastValue.get(id));
        }
    }
}
