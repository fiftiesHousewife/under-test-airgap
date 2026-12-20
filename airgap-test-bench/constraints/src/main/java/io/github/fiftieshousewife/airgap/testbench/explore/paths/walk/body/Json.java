package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Constants;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** The spike's JSON reader and writer: the solver's body is written and read again with these. */
public final class Json {

    private static final Map<Class<?>, String> KINDS = kindsByClass();

    private Json() {
    }

    /**
     * @param s a JSON text
     * @return its value: a map, a list, text, a number, a boolean or null
     */
    public static Object parse(final String s) {
        return new JsonReader(s).value();
    }

    /**
     * @param v a value as {@link #parse(String)} gives
     * @return it written as JSON
     */
    public static String write(final Object v) {
        if (v instanceof Map) {
            return ((Map<?, ?>) v).entrySet()
                    .stream()
                    .map(e -> write(String.valueOf(e.getKey())) + ":" + write(e.getValue()))
                    .collect(Collectors.joining(",", "{", "}"));
        }
        if (v instanceof List) {
            return ((List<?>) v).stream()
                    .map(Json::write)
                    .collect(Collectors.joining(",", "[", "]"));
        }
        return v instanceof String ? quoted((String) v) : scalar(v);
    }

    /**
     * @param v a value as {@link #parse(String)} gives
     * @return its JSON type: number, boolean, string, array or object, else other
     */
    public static String kind(final Object v) {
        return KINDS.entrySet()
                .stream()
                .filter(e -> e.getKey().isInstance(v))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse("other");
    }

    private static String quoted(final String text) {
        return '"' + text.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
    }

    private static boolean isWhole(final Double d) {
        return !d.isInfinite() && !d.isNaN() && Constants.isSameNumber(d, Math.floor(d));
    }

    // A whole number read as a double written without its fraction, and null, a boolean or a number as Java writes it
    private static String scalar(final Object v) {
        if (v instanceof Double && isWhole((Double) v)) {
            return String.valueOf(((Double) v).longValue());
        }
        return String.valueOf(v);
    }

    private static Map<Class<?>, String> kindsByClass() {
        final Map<Class<?>, String> kinds = new LinkedHashMap<>();
        kinds.put(Number.class, "number");
        kinds.put(Boolean.class, "boolean");
        kinds.put(String.class, "string");
        kinds.put(List.class, "array");
        kinds.put(Map.class, "object");
        return kinds;
    }
}
