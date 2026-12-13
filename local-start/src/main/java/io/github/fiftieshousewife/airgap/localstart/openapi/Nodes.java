package io.github.fiftieshousewife.airgap.localstart.openapi;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

// Reads an API document's parts leniently: a part that is missing, or isn't of the kind asked for, reads as empty, as
// documents written by hand or by old generators often hold a part of another kind
final class Nodes {

    private static final List<String> LIMIT_KEYS = Arrays.asList("minimum", "maximum", "exclusiveMinimum",
        "exclusiveMaximum", "minLength", "maxLength", "pattern");
    private static final List<String> TYPED_BY_FORMAT = Arrays.asList("date", "date-time", "uuid", "email");


    private Nodes() {
    }

    private static Object part(final Object node, final String key) {
        return node instanceof Map ? ((Map<?, ?>) node).get(key) : null;
    }

    static Map<?, ?> map(final Object node, final String key) {
        final Object part = node instanceof Map ? ((Map<?, ?>) node).get(key) : null;
        return part instanceof Map ? (Map<?, ?>) part : Collections.emptyMap();
    }

    static List<?> list(final Object node, final String key) {
        final Object part = node instanceof Map ? ((Map<?, ?>) node).get(key) : null;
        return part instanceof List ? (List<?>) part : Collections.emptyList();
    }

    // A part's text; a whole number as written, 17, not as the 17.0 JSON's numbers are read as
    static String text(final Object node, final String key) {
        final Object part = part(node, key);
        if (part instanceof Double) {
            return BigDecimal.valueOf((Double) part).stripTrailingZeros().toPlainString();
        }
        return part == null || part instanceof Map || part instanceof List ? "" : String.valueOf(part);
    }

    // A value's type, or its format where that says it is a date, a date and time, a UUID or an email address, as a
    // string's often does
    static String typeOf(final Map<?, ?> schema) {
        final String format = text(schema, "format");
        return TYPED_BY_FORMAT.contains(format) ? format : type(schema);
    }

    // A schema's type, the first besides null where OpenAPI 3.1 gives a list, as ["boolean", "null"]
    static String type(final Map<?, ?> schema) {
        return list(schema, "type").stream().map(String::valueOf).filter(each -> !"null".equals(each)).findFirst()
                .orElse(text(schema, "type"));
    }

    // The example, default or first allowed value a schema or parameter gives, as text; empty if none
    static String given(final Map<?, ?> schema) {
        for (final String key : new String[] {"example", "default", "x-example"}) {
            if (!text(schema, key).isEmpty()) {
                return text(schema, key);
            }
        }
        final List<?> allowed = list(schema, "enum");
        final Object first = allowed.isEmpty() ? null : allowed.get(0);
        return first == null ? "" : text(Collections.singletonMap("first", first), "first");
    }

    // The values a schema's enum allows, as text
    static List<String> allowed(final Map<?, ?> schema) {
        return list(schema, "enum").stream().filter(Objects::nonNull)
                .map(value -> text(Collections.singletonMap("value", value), "value")).collect(Collectors.toList());
    }

    // The limits a schema puts on a value, each by its key, as text: its bounds, lengths and pattern
    static Map<String, String> limits(final Map<?, ?> schema) {
        final Map<String, String> limits = new LinkedHashMap<>();
        LIMIT_KEYS.stream().filter(key -> !text(schema, key).isEmpty())
                .forEach(key -> limits.put(key, text(schema, key)));
        return limits;
    }

    // An array's item schema, given the array's example where it has none of its own and the array's is one value, as
    // a generator writes for a list of codes
    static Map<?, ?> itemsOf(final Map<?, ?> array) {
        final Map<Object, Object> items = new LinkedHashMap<>(map(array, "items"));
        if (given(items).isEmpty() && !given(array).isEmpty()) {
            items.put("example", given(array));
        }
        return items;
    }
}
