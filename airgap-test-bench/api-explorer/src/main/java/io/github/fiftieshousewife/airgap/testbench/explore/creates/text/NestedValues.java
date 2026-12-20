package io.github.fiftieshousewife.airgap.testbench.explore.creates.text;

import io.github.fiftieshousewife.airgap.testbench.openapi.errors.FieldPaths;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Puts values of fields the API document doesn't give into the JSON body it shapes, each at its path, a nested one in
 * the object its first parts name, an item of a list at the index a part gives, such as order[2], and typed as it
 * reads: true or false as a boolean, a whole number as a number, {} or [] as an empty object or list. Written with
 * airgap's own JSON, as the application's Jackson is only compiled against.
 */
public final class NestedValues {

    private static final List<String> EMPTY = Arrays.asList("{}", "[]");
    private static final Pattern WHOLE = Pattern.compile("-?\\d{1,15}");

    private NestedValues() {
    }

    /**
     * @param body the body the API document shapes
     * @param extra the values to put in it, by path
     * @return the body with the extra values; as it is if it isn't a JSON object, as a single value sent as text isn't
     */
    public static String with(final String body, final Map<String, String> extra) {
        final Object read = body == null || body.isEmpty() ? new LinkedHashMap<>() : parsed(body);
        if (!(read instanceof Map)) {
            return body;
        }
        final Map<String, Object> root = copy((Map<?, ?>) read);
        extra.forEach((path, value) -> put(root, path.split("\\."), value));
        return JsonWriting.of(root);
    }

    private static Object parsed(final String body) {
        try {
            return JsonText.parse(body);
        } catch (IllegalArgumentException notJson) {
            return body;
        }
    }

    private static void put(final Map<String, Object> root, final String[] parts, final String value) {
        Map<String, Object> at = root;
        for (int part = 0; part < parts.length - 1; part++) {
            at = inner(at, parts[part]);
        }
        final String last = parts[parts.length - 1];
        if (FieldPaths.indexOf(last).isPresent()) {
            itemOf(at, last, typed(value));
        } else {
            at.put(last, typed(value));
        }
    }

    // A value put in a list at an index, the list made where the object holds none, and grown to the index by copies
    private static void itemOf(final Map<String, Object> at, final String step, final Object value) {
        final String name = FieldPaths.nameOf(step);
        final int index = FieldPaths.indexOf(step).orElse(0);
        final Object held = at.get(name);
        final List<Object> items = held instanceof List ? new ArrayList<>((List<?>) held) : new ArrayList<>();
        while (items.size() <= index) {
            items.add(value);
        }
        items.set(index, value);
        at.put(name, items);
    }

    // The object a part of a path holds: in a list, the item its index gives, else the first; a new one if none
    private static Map<String, Object> inner(final Map<String, Object> at, final String part) {
        final String name = FieldPaths.nameOf(part);
        final Object held = at.get(name);
        if (isList(held, part)) {
            final List<Object> items = held == null ? new ArrayList<>() : new ArrayList<>((List<?>) held);
            at.put(name, items);
            return item(items, FieldPaths.indexOf(part).orElse(0));
        }
        final Map<String, Object> next = held instanceof Map ? copy((Map<?, ?>) held) : new LinkedHashMap<>();
        at.put(name, next);
        return next;
    }

    // Whether the part holds a list: it does, or holds nothing yet and has an index, so a new list is made
    private static boolean isList(final Object held, final String part) {
        return held instanceof List || held == null && FieldPaths.indexOf(part).isPresent();
    }

    // A list's item at an index, the list grown to it by copies of its first item
    private static Map<String, Object> item(final List<Object> items, final int index) {
        while (items.size() <= index) {
            items.add(items.isEmpty() ? new LinkedHashMap<>() : JsonText.parse(JsonWriting.of(items.get(0))));
        }
        final Object held = items.get(index);
        final Map<String, Object> item = held instanceof Map ? copy((Map<?, ?>) held) : new LinkedHashMap<>();
        items.set(index, item);
        return item;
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
        if (EMPTY.contains(value)) {
            return JsonText.parse(value);
        }
        return WHOLE.matcher(value).matches() ? (Object) Long.valueOf(value) : value;
    }
}
