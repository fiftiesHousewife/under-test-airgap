package io.github.fiftieshousewife.airgap.localstart.answers;

import com.fasterxml.jackson.databind.BeanDescription;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.introspect.BeanPropertyDefinition;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

// Builds JSON for a type the way the application's Jackson reads it: each property Jackson would set, by its JSON
// name, from Jackson's own view of the type, generics resolved; one item in each list, one entry in each map; a value
// that goes round to a type already being built is left null, as is anything deeper than DEEPEST. Each property is
// kept only if the bean reads it back, else null, else it is left out; the answer is kept only if the mapper reads it
// back as the type, otherwise an empty object or list, if those read back. One instance builds one answer.
final class JsonSamples {

    static final int DEEPEST = 5;

    private final ObjectMapper mapper;
    private final Set<Class<?>> open = new HashSet<>();

    JsonSamples(final ObjectMapper mapper) {
        this.mapper = mapper;
    }

    // Returns JSON the mapper reads back as the type, or null if none was found
    JsonNode of(final JavaType type) {
        final JsonNode built = sample(type, "value", 0);
        if (readsBack(built, type)) {
            return built;
        }
        final JsonNode empty = type.isContainerType() && !type.isMapLikeType() ? mapper.createArrayNode()
                : mapper.createObjectNode();
        return readsBack(empty, type) ? empty : null;
    }

    private JsonNode sample(final JavaType type, final String name, final int depth) {
        final JsonNode simple = SimpleValues.of(mapper, type.getRawClass(), name);
        if (simple != null) {
            return simple;
        }
        return depth > DEEPEST || open.contains(type.getRawClass()) ? NullNode.getInstance()
                : structure(type, name, depth);
    }

    // An optional's value, a map or list, or an object
    private JsonNode structure(final JavaType type, final String name, final int depth) {
        return type.isReferenceType() ? sample(type.getReferencedType(), name, depth)
                : type.isContainerType() ? container(type, name, depth) : objectOf(type, depth);
    }

    // A map with one entry, or a list or array with one item
    private JsonNode container(final JavaType type, final String name, final int depth) {
        final JsonNode item = sample(type.getContentType(), name, depth + 1);
        if (type.isMapLikeType()) {
            final ObjectNode map = mapper.createObjectNode();
            return map.set(keyOf(type.getKeyType()), item);
        }
        final ArrayNode list = mapper.createArrayNode();
        return list.add(item);
    }

    private JsonNode objectOf(final JavaType type, final int depth) {
        final Class<?> raw = type.getRawClass();
        return raw == Object.class || JsonNode.class.isAssignableFrom(raw) ? mapper.createObjectNode()
                : bean(type, depth);
    }

    private JsonNode bean(final JavaType type, final int depth) {
        open.add(type.getRawClass());
        final ObjectNode bean = mapper.createObjectNode();
        final BeanDescription description = mapper.getDeserializationConfig().introspect(type);
        for (final BeanPropertyDefinition property : description.findProperties()) {
            if (property.couldDeserialize()) {
                final ObjectNode one = mapper.createObjectNode();
                one.set(property.getName(), sample(property.getPrimaryType(), property.getName(), depth + 1));
                setIfRead(bean, type, one);
            }
        }
        open.remove(type.getRawClass());
        return bean;
    }

    // Sets the bean's one property to its value if the bean reads it back so, else to null if that reads back, else
    // leaves it out: a property this mapper can't read, such as one whose module isn't there, costs the others nothing
    private void setIfRead(final ObjectNode bean, final JavaType type, final ObjectNode property) {
        final String name = property.fieldNames().next();
        if (readsBack(property, type)) {
            bean.set(name, property.get(name));
            return;
        }
        property.set(name, NullNode.getInstance());
        if (readsBack(property, type)) {
            bean.set(name, NullNode.getInstance());
        }
    }

    // A map's key: an enum's first constant, a number, or text
    private String keyOf(final JavaType key) {
        final JsonNode simple = SimpleValues.of(mapper, key.getRawClass(), "key");
        return simple == null || simple.isNull() ? "key" : simple.asText();
    }

    private boolean readsBack(final JsonNode json, final JavaType type) {
        try {
            mapper.readerFor(type).readValue(mapper.treeAsTokens(json));
            return true;
        } catch (IOException | RuntimeException unreadable) {
            return false;
        }
    }
}
