package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// A start's behaviours as a file (schema/airgap-behaviours.schema.json), one behaviour a line so a person can read and
// compare them: behaviours.json in the loop's folder, written by each start, and, once a person approves it by copying
// it there, testing/airgap-behaviours.json, which each start replays. FILE and APPROVED are their names.
final class Behaviours {

    static final String FILE = "behaviours.json";
    static final String APPROVED = "testing/airgap-behaviours.json";

    private Behaviours() {
    }

    // Each behaviour a line, each date near today written relative to it (see RelativeDates)
    static void write(final File file, final List<Behaviour> behaviours, final RelativeDates dates)
            throws IOException {
        final List<String> lines = new ArrayList<>();
        behaviours.forEach(behaviour -> lines.add(JsonWriting.of(json(behaviour.toBuilder()
                .values(dates.written(behaviour.getValues())).build()))));
        TextFiles.write(file, "{\"behaviours\": [\n" + String.join(",\n", lines) + "\n]}\n");
    }

    static List<Behaviour> read(final File file) throws IOException {
        final Map<?, ?> all = (Map<?, ?>) JsonText.parse(TextFiles.read(file));
        return ((List<?>) all.get("behaviours")).stream().map(each -> behaviour((Map<?, ?>) each))
                .collect(Collectors.toList());
    }

    private static Map<String, Object> json(final Behaviour behaviour) {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put("method", behaviour.getMethod());
        json.put("address", behaviour.getAddress());
        json.put("values", behaviour.getValues());
        json.put("given", behaviour.getGiven());
        json.put("status", behaviour.getStatus());
        json.put("ended_at", behaviour.getEndedAt());
        json.put("statements", behaviour.getStatements());
        return json;
    }

    private static Behaviour behaviour(final Map<?, ?> json) {
        final Map<String, String> values = new LinkedHashMap<>();
        ((Map<?, ?>) json.get("values")).forEach((name, value) -> values.put(name.toString(), value.toString()));
        return Behaviour.builder().method(json.get("method").toString()).address(json.get("address").toString())
                .values(values).given(strings(json.get("given"))).status(((Number) json.get("status")).intValue())
                .endedAt(json.get("ended_at").toString()).statements(strings(json.get("statements"))).build();
    }

    private static List<String> strings(final Object list) {
        final List<String> strings = new ArrayList<>();
        ((List<?>) list).forEach(each -> strings.add(each.toString()));
        return strings;
    }
}
