package io.github.fiftieshousewife.airgap.testbench.explore.lending.shared;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// The comparisons the small lending API's code makes on a request's values, written beside its SQL record as the
// agent writes an application's: by the id of the request being served, with where the comparison is, what compared,
// the getter the value was read by, the value and the items it was looked for among
public final class ComparisonRecord {

    private final Path file;
    private String request;

    ComparisonRecord(final Path record) {
        this.file = record.resolveSibling("calls-comparisons.jsonl");
    }

    // The id of the request being served, or null when it was sent with none
    public void serving(final String request) {
        this.request = request;
    }

    // Whether the value read by the getter is among the items, as a list's contains is, recorded
    public boolean among(final String read, final Object value, final List<String> items) throws IOException {
        final String text = String.valueOf(value);
        if (request != null) {
            final StackTraceElement caller = new Throwable().getStackTrace()[1];
            final Map<String, Object> line = new LinkedHashMap<>();
            line.put("id", request);
            line.put("at", String.format(Locale.ROOT, "%s.%s:%d", caller.getClassName(), caller.getMethodName(),
                    caller.getLineNumber()));
            line.put("kind", "contains");
            line.put("read", read);
            line.put("values", Collections.singletonList(text));
            line.put("among", items);
            Files.write(file, (JsonWriting.of(line) + "\n").getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        }
        return items.contains(text);
    }
}
