package io.github.fiftieshousewife.airgap.localstart.explore.lending.reassignments;

import java.util.List;
import java.util.Map;

// Reads a list from a body by its name, as an application's JSON helper does: null where the body lacks the name, and
// the JSON library's IllegalStateException where it holds anything but a list
final class JsonArrays {

    private JsonArrays() {
    }

    static List<?> arrayNamed(final String name, final Map<?, ?> body) {
        final JsonValue object = JsonValue.of(body);
        return object.has(name) ? object.get(name).asArray() : null;
    }
}
