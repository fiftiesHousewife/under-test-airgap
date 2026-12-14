package io.github.fiftieshousewife.airgap.localstart.explore.lending.reassignments;

import java.util.List;
import java.util.Map;

// A value of a JSON body, as a JSON library's element is: an object's member read by its name, and a list read from
// the value itself, which throws, naming only itself, when the value is anything but a list
final class JsonValue {

    private final Object value;

    private JsonValue(final Object value) {
        this.value = value;
    }

    static JsonValue of(final Map<?, ?> body) {
        return new JsonValue(body);
    }

    boolean has(final String name) {
        return value instanceof Map && ((Map<?, ?>) value).containsKey(name);
    }

    JsonValue get(final String name) {
        return new JsonValue(value instanceof Map ? ((Map<?, ?>) value).get(name) : null);
    }

    List<?> asArray() {
        if (value instanceof List) {
            return (List<?>) value;
        }
        throw new IllegalStateException("Not a JSON Array: " + this);
    }

    @Override
    public String toString() {
        return String.valueOf(value);
    }
}
