package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// The JSON kind of each value an example holds, by its field's path, an array's items under []
final class ExampleKinds {

    private static final Map<Class<?>, String> KINDS = new LinkedHashMap<>();

    static {
        KINDS.put(Number.class, "number");
        KINDS.put(Boolean.class, "boolean");
        KINDS.put(String.class, "string");
        KINDS.put(Map.class, "object");
        KINDS.put(List.class, "array");
    }

    private ExampleKinds() {
    }

    static Map<FieldPath, String> of(final Object example) {
        final Map<FieldPath, String> kinds = new LinkedHashMap<>();
        put(kinds, Collections.emptyList(), example);
        return kinds;
    }

    static Optional<String> kindOf(final Object value) {
        return KINDS.entrySet().stream()
                .filter(kind -> kind.getKey().isInstance(value))
                .map(Map.Entry::getValue)
                .findFirst();
    }

    private static void put(final Map<FieldPath, String> kinds, final List<String> steps, final Object value) {
        if (!steps.isEmpty()) {
            kindOf(value).ifPresent(kind -> kinds.put(new FieldPath(steps), kind));
        }
        if (value instanceof Map) {
            ((Map<?, ?>) value).forEach((name, inner) -> put(kinds, then(steps, String.valueOf(name)), inner));
        } else if (value instanceof List && !((List<?>) value).isEmpty()) {
            put(kinds, then(steps, FieldPath.ITEMS), ((List<?>) value).get(0));
        }
    }

    private static List<String> then(final List<String> steps, final String step) {
        final List<String> longer = new ArrayList<>(steps);
        longer.add(step);
        return Collections.unmodifiableList(longer);
    }
}
