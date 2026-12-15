package io.github.fiftieshousewife.airgap.localstart.answers;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

// Builds JSON for a type the way a Jackson reads it: each property Jackson would set, by its JSON name, from Jackson's
// own view of the type, generics resolved; one item in each list, one entry in each map; a value that goes round to a
// type already being built is left null, as is anything deeper than DEEPEST. Each property is kept only if the bean
// reads it back, else null, else it is left out; the answer is kept only if the mapper reads it back as the type,
// otherwise an empty object or list, if those read back. One instance builds one answer. T is the Jackson's type, N
// its JSON tree; Jackson 2 and Jackson 3 each fill in how to read the one and build the other.
abstract class TreeSamples<T, N> {

    static final int DEEPEST = 5;

    private final Set<Class<?>> open = new HashSet<>();

    // {content type, body} for the type named: text for a type read as text, else JSON the mapper reads back as it;
    // nothing for a type that can't be loaded or has no answer that reads back
    final String[] answer(final String typeName) {
        final T type = typeNamed(typeName);
        if (type == null) {
            return new String[0];
        }
        if (CharSequence.class.isAssignableFrom(raw(type)) || raw(type) == byte[].class) {
            return new String[] {"text/plain", "text"};
        }
        final N body = of(type);
        return body == null ? new String[0] : new String[] {"application/json", body.toString()};
    }

    // Returns JSON the mapper reads back as the type, or null if none was found
    final N of(final T type) {
        final N built = sample(type, "value", 0);
        if (readsBack(built, type)) {
            return built;
        }
        final N empty = isContainer(type) && keyOf(type) == null ? list(null) : object();
        return readsBack(empty, type) ? empty : null;
    }

    private N sample(final T type, final String name, final int depth) {
        final N simple = simple(raw(type), name);
        if (simple != null) {
            return simple;
        }
        return depth > DEEPEST || open.contains(raw(type)) ? nothing() : structure(type, name, depth);
    }

    // An optional's value, a map or list, or an object
    private N structure(final T type, final String name, final int depth) {
        final T referenced = referenced(type);
        if (referenced != null) {
            return sample(referenced, name, depth);
        }
        return isContainer(type) ? container(type, name, depth) : objectOf(type, depth);
    }

    // A map with one entry, or a list or array with one item
    private N container(final T type, final String name, final int depth) {
        final N item = sample(contentOf(type), name, depth + 1);
        final T key = keyOf(type);
        return key == null ? list(item) : with(object(), keyText(key), item);
    }

    private N objectOf(final T type, final int depth) {
        return raw(type) == Object.class || isTree(raw(type)) ? object() : bean(type, depth);
    }

    private N bean(final T type, final int depth) {
        open.add(raw(type));
        final N bean = object();
        properties(type).forEach((name, property) -> {
            final N value = readable(type, name, sample(property, name, depth + 1));
            if (value != null) {
                with(bean, name, value);
            }
        });
        open.remove(raw(type));
        return bean;
    }

    // The value, if the type reads it back as its one property, else null JSON if that reads back, else null to leave
    // it out: a property this mapper can't read, such as one whose module isn't there, costs the others nothing
    private N readable(final T type, final String name, final N value) {
        if (readsBack(with(object(), name, value), type)) {
            return value;
        }
        return readsBack(with(object(), name, nothing()), type) ? nothing() : null;
    }

    // A map's key: an enum's first constant, a number, or text
    private String keyText(final T key) {
        final String text = text(simple(raw(key), "key"));
        return text == null ? "key" : text;
    }

    // The type named, as Java writes it, generics and all; null if it can't be loaded
    abstract T typeNamed(String name);

    abstract Class<?> raw(T type);

    // An optional's value type, or null if the type holds no one value
    abstract T referenced(T type);

    // A list's, array's or map's, or null for any other type
    abstract T contentOf(T type);

    // A map's key type, or null for any other type
    abstract T keyOf(T type);

    // Each property the mapper would set, by its JSON name
    abstract Map<String, T> properties(T type);

    // The JSON for an example of a type that isn't an object or a list, as the mapper writes it; null for any other
    abstract N simple(Class<?> type, String name);

    // The text of a JSON value, or null for null or none
    abstract String text(N json);

    abstract boolean isTree(Class<?> type);

    abstract N nothing();

    abstract N object();

    // A list of the one item, or an empty list for null
    abstract N list(N item);

    // The object, with the property set
    abstract N with(N object, String name, N value);

    abstract boolean readsBack(N json, T type);

    private boolean isContainer(final T type) {
        return contentOf(type) != null;
    }
}
