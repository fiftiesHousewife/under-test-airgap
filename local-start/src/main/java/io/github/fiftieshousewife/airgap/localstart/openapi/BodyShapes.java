package io.github.fiftieshousewife.airgap.localstart.openapi;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Turns a body's schema into its shape: an object's properties, an array's one item, and each value a field named for
// its property, with its type and the value the schema gives. A $ref is followed into the document, by its path from
// the root, so OpenAPI 3's components and Swagger 2's definitions are both read; allOf's parts are merged. A schema
// already being followed, which refers to itself, or an object more than MOST_DEPTH objects deep, is left out; an
// array's item is no deeper than the array. A field is named
// by its path from the body, a nested one by its object's name and its own, shipping.address,
// so a nested property doesn't take a value meant for one of the same name elsewhere. A property is sent every time if
// its object requires it, or a response asks for it; any other in its own turn, first with the value the document gives
// as its example, and with the other examples in every other round (see Turns).
final class BodyShapes {

    private static final int MOST_DEPTH = 4;

    private final Map<?, ?> document;
    private final Map<String, Field> fields = new LinkedHashMap<>();
    private final Set<String> following = new HashSet<>();
    private int depth;
    private String prefix = "";
    private boolean withinOptional;

    BodyShapes(final Map<?, ?> document) {
        this.document = document;
    }

    // The fields found in the shapes made so far, in the order first found
    List<Field> found() {
        return new ArrayList<>(fields.values());
    }

    Object shapeOf(final Map<?, ?> schema) {
        return shape(schema, "body");
    }

    private Object shape(final Map<?, ?> schema, final String name) {
        final String ref = Nodes.text(schema, "$ref");
        if (!ref.isEmpty()) {
            return followed(ref, name);
        }
        if (!Nodes.list(schema, "allOf").isEmpty()) {
            return merged(Nodes.list(schema, "allOf"), name);
        }
        return typed(schema, name);
    }

    // An object's properties, an array's one item, or a field
    private Object typed(final Map<?, ?> schema, final String name) {
        final String type = typeOf(schema);
        if ("object".equals(type)) {
            return depth >= MOST_DEPTH ? Collections.emptyMap() : properties(schema);
        }
        return "array".equals(type) ? Collections.singletonList(shape(Nodes.itemsOf(schema), name))
                : field(schema, type, name);
    }


    private Object deeper(final Map<?, ?> schema, final String name) {
        depth++;
        final Object shape = shape(schema, name);
        depth--;
        return shape;
    }

    private static String typeOf(final Map<?, ?> schema) {
        final String type = Nodes.type(schema);
        return type.isEmpty() && !Nodes.map(schema, "properties").isEmpty() ? "object" : type;
    }

    private Object followed(final String ref, final String name) {
        if (!following.add(ref)) {
            return Collections.emptyMap();
        }
        final Object shape = shape(resolved(ref), name);
        following.remove(ref);
        return shape;
    }

    // The part of the document a local $ref, #/components/schemas/Client, names; empty for one in another file
    Map<?, ?> resolved(final String ref) {
        Object part = ref.startsWith("#/") ? document : Collections.emptyMap();
        for (final String step : ref.substring(ref.indexOf('/') + 1).split("/")) {
            part = Nodes.map(part, step.replace("~1", "/").replace("~0", "~"));
        }
        return (Map<?, ?>) part;
    }

    private Object merged(final List<?> parts, final String name) {
        final Map<Object, Object> merged = new LinkedHashMap<>();
        parts.stream()
                .map(part -> shape(part instanceof Map ? (Map<?, ?>) part : Collections.emptyMap(), name))
                .filter(Map.class::isInstance)
                .forEach(shape -> merged.putAll((Map<?, ?>) shape));
        return merged;
    }

    private Map<Object, Object> properties(final Map<?, ?> object) {
        final Map<Object, Object> shape = new LinkedHashMap<>();
        final List<?> required = Nodes.list(object, "required");
        final String outer = prefix;
        Nodes.map(object, "properties").forEach((name, schema) -> {
            prefix = outer.isEmpty() ? String.valueOf(name) : outer + "." + name;
            shape.put(name, property(prefix, schema instanceof Map ? (Map<?, ?>) schema : Collections.emptyMap(),
                    required.contains(name)));
        });
        prefix = outer;
        return shape;
    }

    // A property's shape; a field its object requires, or the item of an array it requires, is sent every time, unless
    // an object or array holding it isn't
    private Object property(final String name, final Map<?, ?> schema, final boolean required) {
        final boolean outer = withinOptional;
        withinOptional = outer || !required;
        final Object part = deeper(schema, name);
        withinOptional = outer;
        return required && !outer ? requiredOf(name, part) : part;
    }

    // The part with its field, or its array's one field, sent every time
    private Object requiredOf(final String name, final Object part) {
        final Object item = part instanceof List ? ((List<?>) part).get(0) : part;
        if (!(item instanceof Field)) {
            return part;
        }
        final Field sent = ((Field) item).toBuilder().required(true).build();
        fields.put(name, sent);
        return part instanceof List ? Collections.singletonList(sent) : sent;
    }

    private Field field(final Map<?, ?> schema, final String type, final String name) {
        final String given = Nodes.given(schema);
        return fields.computeIfAbsent(name, ignoredEach -> Field.builder().name(name).place(Field.Place.BODY)
                .type(type.isEmpty() ? "string" : Nodes.typeOf(schema)).required(false).given(given)
                .allowed(Nodes.allowed(schema)).limits(Nodes.limits(schema)).build());
    }
}
