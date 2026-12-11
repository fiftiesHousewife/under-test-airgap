package io.github.fiftieshousewife.airgap.localstart.answers;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.introspect.BeanPropertyDefinition;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

// JSON for a type the way Jackson 2 reads it (see TreeSamples), with the application's own mapper.
final class JacksonSamples extends TreeSamples<JavaType, JsonNode> {

    private final ObjectMapper mapper;

    JacksonSamples(final ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    JavaType typeNamed(final String name) {
        try {
            return mapper.getTypeFactory().constructFromCanonical(name);
        } catch (IllegalArgumentException unloadable) {
            return null;
        }
    }

    @Override
    Class<?> raw(final JavaType type) {
        return type.getRawClass();
    }

    @Override
    JavaType referenced(final JavaType type) {
        return type.isReferenceType() ? type.getReferencedType() : null;
    }

    @Override
    JavaType contentOf(final JavaType type) {
        return type.isContainerType() ? type.getContentType() : null;
    }

    @Override
    JavaType keyOf(final JavaType type) {
        return type.isMapLikeType() ? type.getKeyType() : null;
    }

    @Override
    Map<String, JavaType> properties(final JavaType type) {
        final Map<String, JavaType> properties = new LinkedHashMap<>();
        mapper.getDeserializationConfig().introspect(type).findProperties().stream()
                .filter(BeanPropertyDefinition::couldDeserialize)
                .forEach(property -> properties.put(property.getName(), property.getPrimaryType()));
        return properties;
    }

    // As the mapper writes an example, or as text if it can't, as with java.time without its module
    @Override
    JsonNode simple(final Class<?> type, final String name) {
        final Object example = Examples.of(type, name);
        try {
            return example == null ? null : mapper.valueToTree(example);
        } catch (IllegalArgumentException unwritable) {
            return TextNode.valueOf(String.valueOf(example));
        }
    }

    @Override
    String text(final JsonNode json) {
        return json == null || json.isNull() ? null : json.asText();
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
    JsonNode object() {
        return mapper.createObjectNode();
    }

    @Override
    JsonNode list(final JsonNode item) {
        final ArrayNode list = mapper.createArrayNode();
        return item == null ? list : list.add(item);
    }

    @Override
    JsonNode with(final JsonNode object, final String name, final JsonNode value) {
        return ((ObjectNode) object).set(name, value);
    }

    @Override
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // the library's own exceptions vary by version
    boolean readsBack(final JsonNode json, final JavaType type) {
        try {
            mapper.readerFor(type).readValue(json);
            return true;
        } catch (IOException | RuntimeException unreadable) {
            return false;
        }
    }
}
