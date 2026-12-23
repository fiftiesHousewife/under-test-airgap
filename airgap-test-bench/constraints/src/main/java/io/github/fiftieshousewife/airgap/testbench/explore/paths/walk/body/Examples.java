package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

// The body the solve starts from: the API document's example for the endpoint, made from its schema
public final class Examples {

    private static final int DEEPEST = 6;

    private Examples() {
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> example(final Object doc, final String path) {
        final Map<String, Object> d = (Map<String, Object>) doc;
        final Object ex = exampleOf(d, bodySchema(d, path), 0);
        return ex instanceof Map ? (Map<String, Object>) ex : new LinkedHashMap<>();
    }

    /**
     * @return each field at the top of the body that the document's schema declares a list or an object, with
     *     "array" or "object"
     */
    @SuppressWarnings("unchecked")
    public static Map<String, String> shapes(final Object doc, final String path) {
        final Map<String, Object> d = (Map<String, Object>) doc;
        final Map<String, String> shapes = new LinkedHashMap<>();
        final Map<String, Object> body = resolved(d, bodySchema(d, path));
        ((Map<String, Object>) body.getOrDefault("properties", Collections.emptyMap())).forEach((k, v) -> {
            final Map<String, Object> field = resolved(d, (Map<String, Object>) v);
            final Object type = field.containsKey("properties") ? "object" : field.get("type");
            if ("array".equals(type) || "object".equals(type)) {
                shapes.put(k, (String) type);
            }
        });
        return shapes;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> bodySchema(final Map<String, Object> d, final String path) {
        final Map<String, Object> op = (Map<String, Object>) ((Map<String, Object>) ((Map<String, Object>) d
                .get("paths")).get(path)).get("post");
        final Map<String, Object> content = (Map<String, Object>) ((Map<String, Object>) op.get("requestBody"))
                .get("content");
        return (Map<String, Object>) ((Map<String, Object>) content.values().iterator().next()).get("schema");
    }

    // The schema, or the one it refers to, followed to a schema with no reference
    private static Map<String, Object> resolved(final Map<String, Object> doc, final Map<String, Object> schema) {
        Map<String, Object> at = orEmpty(schema);
        for (int depth = 0; at.containsKey("$ref") && depth <= DEEPEST; depth++) {
            at = orEmpty(referenced(doc, at));
        }
        return at;
    }

    private static Map<String, Object> orEmpty(final Map<String, Object> schema) {
        return schema == null ? Collections.emptyMap() : schema;
    }

    @SuppressWarnings("unchecked")
    public static Object exampleOf(final Map<String, Object> doc, final Map<String, Object> schema, final int depth) {
        if (schema == null || depth > DEEPEST) {
            return null;
        }
        if (schema.containsKey("$ref")) {
            return exampleOf(doc, referenced(doc, schema), depth + 1);
        }
        return schema.containsKey("example") ? schema.get("example") : made(doc, schema, depth);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> referenced(final Map<String, Object> doc, final Map<String, Object> schema) {
        final String name = lastPart((String) schema.get("$ref"));
        final Map<String, Object> components = (Map<String, Object>) doc.get("components");
        return (Map<String, Object>) ((Map<String, Object>) components.get("schemas")).get(name);
    }

    // An object made of its properties' examples, or a list of one item made of the item's; left out when it
    // would be empty, as a value no document shows
    @SuppressWarnings("unchecked")
    private static Object made(final Map<String, Object> doc, final Map<String, Object> schema, final int depth) {
        if (schema.containsKey("properties")) {
            final Map<String, Object> made = new LinkedHashMap<>();
            ((Map<String, Object>) schema.get("properties")).forEach((k, v) -> Optional
                    .ofNullable(exampleOf(doc, (Map<String, Object>) v, depth + 1))
                    .ifPresent(e -> made.put(k, e)));
            return made.isEmpty() ? null : made;
        }
        if (!"array".equals(schema.get("type"))) {
            return null;
        }
        final Object item = exampleOf(doc, (Map<String, Object>) schema.get("items"), depth + 1);
        return item == null ? null : new ArrayList<>(Collections.singletonList(item));
    }

    private static String lastPart(final String ref) {
        return ref.substring(ref.lastIndexOf('/') + 1);
    }
}
