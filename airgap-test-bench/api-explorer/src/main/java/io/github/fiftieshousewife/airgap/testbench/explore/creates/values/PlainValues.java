package io.github.fiftieshousewife.airgap.testbench.explore.creates.values;

import io.github.fiftieshousewife.airgap.testbench.types.JavaTypes;
import java.util.HashMap;
import java.util.Map;

/** The plain value of a type the document gives no example for: true, none for text, {} or [], a format's, else 1. */
public final class PlainValues {

    private static final Map<String, String> BY_TYPE = byType();

    private PlainValues() {
    }

    /** @param type a field's type or format @return its plain value; null for text, which a marker is sent instead */
    public static String ofType(final String type) {
        return BY_TYPE.containsKey(type) ? BY_TYPE.get(type) : JavaTypes.plainOf(type).orElse("1");
    }

    private static Map<String, String> byType() {
        final Map<String, String> plains = new HashMap<>();
        plains.put("boolean", "true");
        plains.put("string", null);
        plains.put("object", "{}");
        plains.put("array", "[]");
        return plains;
    }
}
