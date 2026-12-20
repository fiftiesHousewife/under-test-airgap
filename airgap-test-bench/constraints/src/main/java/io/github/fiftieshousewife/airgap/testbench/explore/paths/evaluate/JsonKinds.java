package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.Value;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

// Whether a JSON value is of a kind a JSON library's read asks for: an object, an array or a number
final class JsonKinds {

    private static final Map<String, Predicate<Object>> BY_KIND = kinds();

    private JsonKinds() {
    }

    static boolean is(final Object value, final String kind) {
        return BY_KIND.containsKey(kind) && BY_KIND.get(kind).test(value);
    }

    private static Map<String, Predicate<Object>> kinds() {
        final Map<String, Predicate<Object>> kinds = new HashMap<>();
        kinds.put("object", Map.class::isInstance);
        kinds.put("array", List.class::isInstance);
        kinds.put("number", value -> value instanceof Number || value instanceof String && isNumber((String) value));
        return kinds;
    }

    // An array's first item, which a loop over its items reads; none for an empty array
    static Value firstItem(final Object array) {
        return array instanceof List ? Value.of(((List<?>) array).isEmpty() ? null : ((List<?>) array).get(0))
                : Value.undecided();
    }

    private static boolean isNumber(final String text) {
        try {
            Double.parseDouble(text);
            return true;
        } catch (final NumberFormatException notANumber) {
            return false;
        }
    }
}
