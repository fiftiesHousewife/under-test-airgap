package io.github.fiftieshousewife.airgap.gradle.localstart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Typed reads of read JSON, where a missing or mistyped value counts as absent.
final class Values {

    private Values() {
    }

    static String text(final Map<?, ?> object, final String name, final String otherwise) {
        final Object value = object.get(name);
        return value instanceof String ? (String) value : otherwise;
    }

    static List<String> texts(final Map<?, ?> object, final String name) {
        final Object value = object.get(name);
        final List<String> texts = new ArrayList<>();
        if (value instanceof List) {
            for (final Object each : (List<?>) value) {
                texts.add(String.valueOf(each));
            }
        }
        return texts;
    }

    static Map<?, ?> map(final Map<?, ?> object, final String name) {
        final Object value = object == null ? null : object.get(name);
        return value instanceof Map ? (Map<?, ?>) value : Collections.emptyMap();
    }

    static Map<String, String> textMap(final Map<?, ?> object, final String name) {
        final Map<String, String> texts = new LinkedHashMap<>();
        for (final Map.Entry<?, ?> entry : map(object, name).entrySet()) {
            texts.put(String.valueOf(entry.getKey()), String.valueOf(entry.getValue()));
        }
        return texts;
    }

    static int number(final Map<?, ?> object, final String name, final int otherwise) {
        final Object value = object.get(name);
        return value instanceof Number ? ((Number) value).intValue() : otherwise;
    }

    static List<?> list(final Map<?, ?> object, final String name) {
        final Object value = object.get(name);
        return value instanceof List ? (List<?>) value : Collections.emptyList();
    }
}
