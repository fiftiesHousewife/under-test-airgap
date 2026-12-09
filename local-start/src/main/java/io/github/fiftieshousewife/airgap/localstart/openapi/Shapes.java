package io.github.fiftieshousewife.airgap.localstart.openapi;

import io.github.fiftieshousewife.airgap.localstart.web.FormText;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// A body's shape filled with the values given its fields: as JSON, each value in its type, a property with no value
// left out, as is an object or array that holds none; or as a form, each field with a value
final class Shapes {

    private Shapes() {
    }

    // The shape as JsonWriting writes it; null if nothing in it has a value
    static Object filled(final Object shape, final Map<String, String> values) {
        if (shape instanceof FilledBody) {
            return ((FilledBody) shape).filled(values);
        }
        if (shape instanceof Field) {
            final String value = values.get(((Field) shape).getName());
            return value == null ? null : ((Field) shape).typed(value);
        }
        return shape instanceof List ? list((List<?>) shape, values) : object((Map<?, ?>) shape, values);
    }

    private static Map<Object, Object> object(final Map<?, ?> shape, final Map<String, String> values) {
        final Map<Object, Object> object = new LinkedHashMap<>();
        shape.forEach((name, part) -> {
            final Object value = filled(part, values);
            if (holdsAValue(value)) {
                object.put(name, value);
            }
        });
        return object;
    }

    private static List<Object> list(final List<?> shape, final Map<String, String> values) {
        final List<Object> list = new ArrayList<>();
        for (final Object item : shape) {
            final Object value = filled(item, values);
            if (holdsAValue(value)) {
                list.add(value);
            }
        }
        return list;
    }

    // Not null, nor an object or array with nothing in it, which an application may reject as a field it doesn't take
    private static boolean holdsAValue(final Object value) {
        if (value instanceof Map) {
            return !((Map<?, ?>) value).isEmpty();
        }
        return value instanceof List ? !((List<?>) value).isEmpty() : value != null;
    }

    static String form(final List<Field> fields, final Map<String, String> values) {
        final List<String> pairs = new ArrayList<>();
        fields.stream().filter(field -> values.containsKey(field.getName())).forEach(field -> pairs.add(
                FormText.encoded(field.getName()) + "=" + FormText.encoded(values.get(field.getName()))));
        return String.join("&", pairs);
    }
}
