package io.github.fiftieshousewife.airgap.testbench.explore;

import io.github.fiftieshousewife.airgap.testbench.explore.dates.RelativeDates;
import io.github.fiftieshousewife.airgap.testbench.files.TextFiles;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

// A start's behaviours as a file (schema/airgap-behaviours.schema.json), one behaviour a line so a person can read and
// compare them: behaviours.json in the loop's folder, written by each start, and, once a person approves it by copying
// it there, testing/airgap-behaviours.json, which each start replays. FILE and APPROVED are their names.
final class Behaviours {

    static final String FILE = "behaviours.json";
    static final String APPROVED = "testing/airgap-behaviours.json";
    private static final String SETS_COOKIE = "sets_cookie";

    private Behaviours() {
    }

    // Each behaviour a line, each date near today written relative to it (see RelativeDates), in its values and in
    // its request
    static void write(final File file, final List<Behaviour> behaviours, final RelativeDates dates)
            throws IOException {
        final List<String> lines = new ArrayList<>();
        behaviours.forEach(behaviour -> lines.add(JsonWriting.of(json(withRelativeDates(behaviour, dates)))));
        TextFiles.write(file, "{\"behaviours\": [\n" + String.join(",\n", lines) + "\n]}\n");
    }

    private static Behaviour withRelativeDates(final Behaviour behaviour, final RelativeDates dates) {
        final Map<String, String> written = dates.written(behaviour.getValues());
        final Map<String, String> tokens = new LinkedHashMap<>();
        behaviour.getValues().forEach((name, value) -> {
            if (!value.equals(written.get(name))) {
                tokens.put(value, written.get(name));
            }
        });
        return behaviour.toBuilder().values(written)
                .request(behaviour.getRequest() == null ? null : behaviour.getRequest().tokened(tokens)).build();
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
        putUnlessEmpty(json, "reads", behaviour.getReads());
        putUnlessEmpty(json, "writes", behaviour.getWrites());
        putUnlessEmpty(json, "data", behaviour.getData());
        putUnlessEmpty(json, "group", behaviour.getGroup());
        putUnlessEmpty(json, "operation", behaviour.getOperation());
        putUnlessEmpty(json, "reason", behaviour.getReason());
        Optional.ofNullable(behaviour.getRequest()).ifPresent(sent -> json.put("request", request(sent)));
        Optional.of(behaviour).filter(Behaviour::isCookieSet).ifPresent(ignoredSet -> json.put(SETS_COOKIE, true));
        return json;
    }

    private static Map<String, Object> request(final RequestSent sent) {
        final Map<String, Object> json = new LinkedHashMap<>();
        json.put("address", sent.getAddress());
        putUnlessEmpty(json, "content_type", sent.getContentType());
        putUnlessEmpty(json, "body", sent.getBody());
        if (!sent.getHeaders().isEmpty()) {
            json.put("headers", sent.getHeaders());
        }
        return json;
    }

    private static void putUnlessEmpty(final Map<String, Object> json, final String key, final String value) {
        if (!value.isEmpty()) {
            json.put(key, value);
        }
    }

    private static void putUnlessEmpty(final Map<String, Object> json, final String key, final List<String> value) {
        if (!value.isEmpty()) {
            json.put(key, value);
        }
    }

    private static Behaviour behaviour(final Map<?, ?> json) {
        final Map<String, String> values = new LinkedHashMap<>();
        ((Map<?, ?>) json.get("values")).forEach((name, value) -> values.put(name.toString(), value.toString()));
        return Behaviour.builder().method(json.get("method").toString()).address(json.get("address").toString())
                .values(values).given(strings(json.get("given"))).status(((Number) json.get("status")).intValue())
                .endedAt(json.get("ended_at").toString()).statements(strings(json.get("statements")))
                .reads(Values.texts(json, "reads")).writes(Values.texts(json, "writes"))
                .data(Values.texts(json, "data"))
                .group(Values.text(json, "group", "")).operation(Values.text(json, "operation", ""))
                .reason(Values.text(json, "reason", "")).request(requestOf(json.get("request")))
                .cookieSet(Boolean.TRUE.equals(json.get(SETS_COOKIE))).build();
    }

    private static RequestSent requestOf(final Object json) {
        if (!(json instanceof Map)) {
            return null;
        }
        final Map<?, ?> request = (Map<?, ?>) json;
        return RequestSent.builder().address(Values.text(request, "address", "/"))
                .contentType(Values.text(request, "content_type", "")).body(Values.text(request, "body", ""))
                .headers(Values.textMap(request, "headers")).build();
    }

    private static List<String> strings(final Object list) {
        final List<String> strings = new ArrayList<>();
        ((List<?>) list).forEach(each -> strings.add(each.toString()));
        return strings;
    }
}
