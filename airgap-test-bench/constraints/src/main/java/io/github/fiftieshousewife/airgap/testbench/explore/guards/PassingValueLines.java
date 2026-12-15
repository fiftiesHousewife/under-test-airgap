package io.github.fiftieshousewife.airgap.testbench.explore.guards;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// The lines a question of a passing value goes to its JVM and comes back in, one JSON object each: the check and the
// field it reads; and the value that passes it, or none. A number goes as a JSON number, text as a string.
final class PassingValueLines {

    private static final String FIELD = "field";
    private static final String VALUE = "value";

    private PassingValueLines() {
    }

    static String question(final Guard guard, final String field) {
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("entity", guard.getEntity());
        line.put("method", guard.getMethod());
        line.put("passes", guard.isPasses());
        line.put(FIELD, field);
        line.put("candidates", guard.getCandidates());
        return JsonWriting.of(line);
    }

    // The value found for the question on the line
    static String answer(final String question, final PassingValues values) {
        final Map<?, ?> read = (Map<?, ?>) JsonText.parse(question);
        final Object candidates = read.get("candidates");
        final Guard guard = Guard.builder().entity(String.valueOf(read.get("entity")))
                .method(String.valueOf(read.get("method"))).passes(Boolean.TRUE.equals(read.get("passes")))
                .candidates(candidates instanceof List ? (List<?>) candidates : Collections.emptyList()).build();
        return JsonWriting.of(values.valueFor(guard, String.valueOf(read.get(FIELD)))
                .map(value -> Collections.singletonMap(VALUE, value)).orElse(Collections.emptyMap()));
    }

    static Optional<String> valueIn(final String answer) {
        final Object read = JsonText.parse(answer);
        return read instanceof Map && ((Map<?, ?>) read).get(VALUE) instanceof String
                ? Optional.of((String) ((Map<?, ?>) read).get(VALUE)) : Optional.empty();
    }
}
