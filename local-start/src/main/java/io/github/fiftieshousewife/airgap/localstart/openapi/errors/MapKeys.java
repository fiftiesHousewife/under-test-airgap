package io.github.fiftieshousewife.airgap.localstart.openapi.errors;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The keys a 400 asks for in an object the request sent empty, as an application whose settings are a map of text
 * responds when a key it needs is missing: an error that names no field but says something is required, missing or
 * not provided, with the key only among its arguments, such as {@code {"developerMessage":
 * "required.config.field.not.provided", "args": [{"value": "Payload URL"}]}}. The keys go in the one object sent
 * as {@code {}}, so none are asked for where no object or several were sent empty.
 */
public final class MapKeys {

    private static final Pattern REQUIRED = Pattern.compile("required|missing|not provided|must be (?:provided|given)",
            Pattern.CASE_INSENSITIVE);
    private static final String EMPTY_OBJECT = "{}";
    private static final Set<String> VALUE_KEYS = new HashSet<>(Arrays.asList("value", "arg", "argument", "key",
            "name"));

    private MapKeys() {
    }

    /**
     * @param response the response's body
     * @param sent the fields the request held, with their values
     * @return each key asked for, as a path into the object sent empty, such as {@code config.Payload URL}
     */
    public static Set<String> toSend(final String response, final Map<String, String> sent) {
        final List<String> empty = sent.entrySet().stream().filter(each -> EMPTY_OBJECT.equals(each.getValue()))
                .map(Map.Entry::getKey).collect(Collectors.toList());
        if (empty.size() != 1) {
            return new LinkedHashSet<>();
        }
        return ErrorEntries.of(response).stream()
                .filter(entry -> entry.getName().isEmpty() && entry.says(REQUIRED))
                .flatMap(entry -> entry.getFields().values().stream().filter(value -> !(value instanceof String))
                        .flatMap(value -> texts(value, null)))
                .filter(key -> !key.isEmpty() && !sent.containsKey(key))
                .map(key -> String.format(Locale.ROOT, "%s.%s", empty.get(0), key))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    // The texts within an error's arguments, at any depth: a list's own, and those under a key that holds a value,
    // not a type or a code beside it
    private static Stream<String> texts(final Object node, final Object key) {
        if (node instanceof Map) {
            return ((Map<?, ?>) node).entrySet().stream().flatMap(each -> texts(each.getValue(), each.getKey()));
        }
        if (node instanceof Collection) {
            return ((Collection<?>) node).stream().flatMap(item -> texts(item, null));
        }
        return isValue(node, key) ? Stream.of((String) node) : Stream.empty();
    }

    private static boolean isValue(final Object node, final Object key) {
        return node instanceof String && (key == null || VALUE_KEYS.contains(key));
    }
}
