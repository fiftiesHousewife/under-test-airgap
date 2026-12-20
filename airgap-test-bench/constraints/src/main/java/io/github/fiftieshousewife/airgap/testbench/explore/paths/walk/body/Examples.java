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
        final Map<String, Object> op = (Map<String, Object>) ((Map<String, Object>) ((Map<String, Object>) d
                .get("paths")).get(path)).get("post");
        final Map<String, Object> content = (Map<String, Object>) ((Map<String, Object>) op.get("requestBody"))
                .get("content");
        final Map<String, Object> schema = (Map<String, Object>) ((Map<String, Object>) content.values().iterator()
                .next()).get("schema");
        final Object ex = exampleOf(d, schema, 0);
        return ex instanceof Map ? (Map<String, Object>) ex : new LinkedHashMap<>();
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
