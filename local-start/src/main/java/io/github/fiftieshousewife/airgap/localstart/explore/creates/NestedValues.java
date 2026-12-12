package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.regex.Pattern;

// Puts values of fields the API document doesn't give into the JSON body it shapes, each at its path, a nested one in
// the object its first parts name, and typed as it reads: true or false as a boolean, a whole number as a number
final class NestedValues {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern WHOLE = Pattern.compile("-?\\d{1,15}");

    private NestedValues() {
    }

    static String with(final String body, final Map<String, String> extra) {
        try {
            final JsonNode read = read(body);
            if (!read.isObject()) {
                return body;
            }
            extra.forEach((path, value) -> put((ObjectNode) read, path.split("\\."), value));
            return JSON.writeValueAsString(read);
        } catch (JsonProcessingException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
    }

    private static JsonNode read(final String body) throws JsonProcessingException {
        return body == null || body.isEmpty() ? JSON.createObjectNode() : JSON.readTree(body);
    }

    private static void put(final ObjectNode root, final String[] parts, final String value) {
        ObjectNode at = root;
        for (int part = 0; part < parts.length - 1; part++) {
            final JsonNode inner = at.get(parts[part]);
            at = inner instanceof ObjectNode ? (ObjectNode) inner : at.putObject(parts[part]);
        }
        typed(at, parts[parts.length - 1], value);
    }

    private static void typed(final ObjectNode at, final String name, final String value) {
        if ("true".equals(value) || "false".equals(value)) {
            at.put(name, Boolean.parseBoolean(value));
        } else if (WHOLE.matcher(value).matches()) {
            at.put(name, Long.parseLong(value));
        } else {
            at.put(name, value);
        }
    }
}
