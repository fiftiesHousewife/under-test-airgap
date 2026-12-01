package io.github.fiftieshousewife.airgap.localstart.json;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Typed reads of read JSON, where a missing value counts as absent, and one of the wrong type, or a key nobody reads,
 * stops the read naming it, so a mistake in the settings is never quietly replaced by a default.
 */
public final class Values {

    private static final Map<Class<?>, String> TYPE_NAMES = typeNames();

    private Values() {
    }

    private static Map<Class<?>, String> typeNames() {
        final Map<Class<?>, String> names = new HashMap<>();
        names.put(String.class, "text");
        names.put(Number.class, "a number");
        names.put(List.class, "a list");
        names.put(Map.class, "an object");
        return names;
    }

    public static String text(final Map<?, ?> object, final String name, final String otherwise) {
        final Object value = typed(object, name, String.class);
        return value == null ? otherwise : (String) value;
    }

    // Returns the value, or null if it isn't there
    private static Object typed(final Map<?, ?> object, final String name, final Class<?> type) {
        final Object value = object == null ? null : object.get(name);
        if (value != null && !type.isInstance(value)) {
            throw new IllegalArgumentException(name + " should be " + TYPE_NAMES.get(type) + ", not " + value);
        }
        return value;
    }

    /** keys: every key the object may have; where: what the object is, for the message */
    public static void onlyKnown(final Map<?, ?> object, final Collection<String> keys, final String where) {
        for (final Object key : object.keySet()) {
            if (!keys.contains(String.valueOf(key))) {
                throw new IllegalArgumentException(where + " has no setting " + key + "; it may have " + keys);
            }
        }
    }

    public static Map<?, ?> object(final Object value, final String where) {
        if (!(value instanceof Map)) {
            throw new IllegalArgumentException(where + " should be an object, not " + value);
        }
        return (Map<?, ?>) value;
    }

    public static List<String> texts(final Map<?, ?> object, final String name) {
        final List<String> texts = new ArrayList<>();
        for (final Object each : list(object, name)) {
            texts.add(String.valueOf(each));
        }
        return texts;
    }

    public static List<Integer> numbers(final Map<?, ?> object, final String name) {
        final List<Integer> numbers = new ArrayList<>();
        for (final Object each : list(object, name)) {
            if (!(each instanceof Number)) {
                throw new IllegalArgumentException("each of " + name + " should be a number, not " + each);
            }
            numbers.add(((Number) each).intValue());
        }
        return numbers;
    }

    public static Map<?, ?> map(final Map<?, ?> object, final String name) {
        final Object value = typed(object, name, Map.class);
        return value == null ? Collections.emptyMap() : (Map<?, ?>) value;
    }

    public static Map<String, String> textMap(final Map<?, ?> object, final String name) {
        final Map<String, String> texts = new LinkedHashMap<>();
        for (final Map.Entry<?, ?> entry : map(object, name).entrySet()) {
            texts.put(String.valueOf(entry.getKey()), String.valueOf(entry.getValue()));
        }
        return texts;
    }

    public static int number(final Map<?, ?> object, final String name, final int otherwise) {
        final Object value = typed(object, name, Number.class);
        return value == null ? otherwise : ((Number) value).intValue();
    }

    public static List<?> list(final Map<?, ?> object, final String name) {
        final Object value = typed(object, name, List.class);
        return value == null ? Collections.emptyList() : (List<?>) value;
    }
}
