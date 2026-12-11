package io.github.fiftieshousewife.airgap.localstart.answers;

import java.util.LinkedHashMap;
import java.util.Map;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.introspect.BeanPropertyDefinition;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.NullNode;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.node.StringNode;

// JSON for a type the way Jackson 3 reads it (see TreeSamples), with the application's own mapper. Its type methods
// are named as Jackson 2's, but are another library's, so they can't be shared with JacksonSamples.
final class Jackson3Samples extends TreeSamples<JavaType, JsonNode> {

    private final ObjectMapper mapper;

    Jackson3Samples(final ObjectMapper mapper) {
        this.mapper = mapper;
    }

    // Jackson 3 introspects a type only through a context; the mapper's public one, as Jackson 2's introspect gave
    @Override
    Map<String, JavaType> properties(final JavaType type) {
        final Map<String, JavaType> properties = new LinkedHashMap<>();
        mapper._deserializationContext().introspectBeanDescription(type).findProperties().stream()
                .filter(BeanPropertyDefinition::couldDeserialize)
                .forEach(property -> properties.put(property.getName(), property.getPrimaryType()));
        return properties;
    }

    @Override
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // the library's own exceptions vary by version
    boolean readsBack(final JsonNode json, final JavaType type) {
        try {
            mapper.readerFor(type).readValue(json);
            return true;
        } catch (RuntimeException unreadable) {
            return false;
        }
    }

    @Override
    JavaType keyOf(final JavaType type) {
        return type.isMapLikeType() ? type.getKeyType() : null;
    }

    @Override
    Class<?> raw(final JavaType type) {
        return type.getRawClass();
    }

    // As the mapper writes an example, or as text if it can't, as with a type it has no module for
    @Override
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // the library's own exceptions vary by version
    JsonNode simple(final Class<?> type, final String name) {
        final Object example = Examples.of(type, name);
        try {
            return example == null ? null : mapper.valueToTree(example);
        } catch (RuntimeException unwritable) {
            return StringNode.valueOf(String.valueOf(example));
        }
    }

    @Override
    JavaType contentOf(final JavaType type) {
        return type.isContainerType() ? type.getContentType() : null;
    }

    @Override
    String text(final JsonNode json) {
        return json == null || json.isNull() ? null : json.asString();
    }

    @Override
    JavaType referenced(final JavaType type) {
        return type.isReferenceType() ? type.getReferencedType() : null;
    }

    @Override
    boolean isTree(final Class<?> type) {
        return JsonNode.class.isAssignableFrom(type);
    }

    @Override
    JsonNode nothing() {
        return NullNode.getInstance();
    }

    @Override
    JsonNode with(final JsonNode object, final String name, final JsonNode value) {
        return ((ObjectNode) object).set(name, value);
    }

    @Override
    JsonNode list(final JsonNode item) {
        final ArrayNode list = mapper.createArrayNode();
        return item == null ? list : list.add(item);
    }

    @Override
    JsonNode object() {
        return mapper.createObjectNode();
    }

    @Override
    JavaType typeNamed(final String name) {
        try {
            return mapper.getTypeFactory().constructFromCanonical(name);
        } catch (IllegalArgumentException unloadable) {
            return null;
        }
    }
}
