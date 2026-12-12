package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

// Puts values of fields the API document doesn't give into the JSON body it shapes, each at its path, a nested one in
// the object its first parts name, and typed as it reads: true or false as a boolean, a whole number as a number.
// Written with airgap's own JSON, as the application's Jackson is only compiled against
final class NestedValues {

    private static final Pattern WHOLE = Pattern.compile("-?\\d{1,15}");

    private NestedValues() {
    }

    static String with(final String body, final Map<String, String> extra) {
        final Object read = body == null || body.isEmpty() ? new LinkedHashMap<>() : JsonText.parse(body);
        if (!(read instanceof Map)) {
            return body;
        }
        final Map<String, Object> root = copy((Map<?, ?>) read);
        extra.forEach((path, value) -> put(root, path.split("\\."), value));
        return JsonWriting.of(root);
    }

    private static void put(final Map<String, Object> root, final String[] parts, final String value) {
        Map<String, Object> at = root;
        for (int part = 0; part < parts.length - 1; part++) {
            final Object inner = at.get(parts[part]);
            final Map<String, Object> next = inner instanceof Map ? copy((Map<?, ?>) inner) : new LinkedHashMap<>();
            at.put(parts[part], next);
            at = next;
        }
        at.put(parts[parts.length - 1], typed(value));
    }

    private static Map<String, Object> copy(final Map<?, ?> object) {
        final Map<String, Object> copy = new LinkedHashMap<>();
        object.forEach((name, value) -> copy.put(String.valueOf(name), value));
        return copy;
    }

    private static Object typed(final String value) {
        if ("true".equals(value) || "false".equals(value)) {
            return Boolean.valueOf(value);
        }
        return WHOLE.matcher(value).matches() ? (Object) Long.valueOf(value) : value;
    }
}
