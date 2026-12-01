package io.github.fiftieshousewife.airgap.localstart.answers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.TextNode;

// The JSON for a value that isn't an object or a list (see Examples), written as the application's Jackson writes it,
// so it reads back; null for anything else.
final class SimpleValues {

    private SimpleValues() {
    }

    // name: the property's name, which text is named after
    static JsonNode of(final ObjectMapper mapper, final Class<?> type, final String name) {
        final Object example = Examples.of(type, name);
        return example == null ? null : written(mapper, example);
    }

    // As the mapper writes it, or as text if it can't, as with java.time without its module
    private static JsonNode written(final ObjectMapper mapper, final Object value) {
        try {
            return mapper.valueToTree(value);
        } catch (IllegalArgumentException unwritable) {
            return TextNode.valueOf(String.valueOf(value));
        }
    }
}
