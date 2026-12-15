package io.github.fiftieshousewife.airgap.testbench.types;

import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The table from the Java type of a create's body field to the format the explorer types the field with, and the
 * plain value it sends one with no example where a marker can't hold the type's form: {@code java-types.json} beside
 * this class (schema/airgap-java-types.schema.json).
 */
public final class JavaTypes {

    private static final String FILE = "java-types.json";
    private static final Map<String, String> FORMATS = new HashMap<>();
    private static final Map<String, String> PLAINS = new HashMap<>();
    private static final Map<String, String> PLAINS_BY_JAVA = new HashMap<>();
    private static final Map<String, String> JSON = new HashMap<>();
    private static final Set<String> DATED = new HashSet<>();
    private static final Set<String> DATED_FORMATS = new HashSet<>();
    private static final Set<String> MARKED_FORMATS = new HashSet<>();

    static {
        TableFile.rows(JavaTypes.class, FILE, "types").forEach(JavaTypes::add);
    }

    private JavaTypes() {
    }

    /**
     * @param java the type's name as Java writes it, such as {@code java.util.UUID} or {@code byte[]}
     * @param formatted whether the field's own annotation, such as {@code @JsonFormat}, gives it a pattern
     * @return the format the field is typed with; none for a type the table doesn't hold, or a dated type given a
     *     pattern of its own
     */
    public static Optional<String> formatOf(final String java, final boolean formatted) {
        return formatted && DATED.contains(java) ? Optional.empty() : Optional.ofNullable(FORMATS.get(java));
    }

    /**
     * @param format a field's format
     * @return the value a field of it with no example is sent, if a marker can't hold its form
     */
    public static Optional<String> plainOf(final String format) {
        return Optional.ofNullable(PLAINS.get(format));
    }

    /**
     * @param java a type's name as Java writes it, or as a message names it, such as {@code java.lang.Long}
     * @return a value of the type a field holding one is sent, if the table holds one
     */
    public static Optional<String> plainOfJava(final String java) {
        return Optional.ofNullable(PLAINS_BY_JAVA.get(java));
    }

    /**
     * @param java a type's name as Java writes it, such as {@code java.lang.Long}, {@code int} or
     *     {@code java.util.List}
     * @return its JSON type: integer, number, boolean, object for a map or array for a collection; none for a type
     *     JSON writes as text, or one the table doesn't hold
     */
    public static Optional<String> jsonOf(final String java) {
        return Optional.ofNullable(JSON.get(java));
    }

    /**
     * @param format a format an API document gives a field
     * @return whether the table holds it, so the field is typed by its format rather than its JSON type
     */
    public static boolean isFormat(final String format) {
        return FORMATS.containsValue(format);
    }

    /**
     * @param format a field's format
     * @return whether a field of it is sent its unique value marker on a create's first request
     */
    public static boolean isMarked(final String format) {
        return MARKED_FORMATS.contains(format);
    }

    /**
     * @param format a field's format, or null for a field with none
     * @return whether it is a date's or a time's, which a field is sent the run's date or time in
     */
    public static boolean isDated(final String format) {
        return DATED_FORMATS.contains(format);
    }

    /**
     * @param format a field's format
     * @return whether a field of it is text in JSON, as a currency, a locale or a UUID is
     */
    public static boolean isText(final String format) {
        return FORMATS.containsValue(format) && !DATED_FORMATS.contains(format);
    }

    private static void add(final Map<?, ?> row) {
        final String java = Values.text(row, "java", "");
        final Optional<String> plain = Optional.ofNullable(row.get("plain")).map(String::valueOf);
        plain.ifPresent(value -> PLAINS_BY_JAVA.put(java, value));
        Optional.ofNullable(row.get("json")).map(String::valueOf).ifPresent(json -> JSON.put(java, json));
        Optional.ofNullable(row.get("format")).map(String::valueOf).ifPresent(format -> {
            FORMATS.put(java, format);
            plain.ifPresent(value -> PLAINS.putIfAbsent(format, value));
        });
        if (Boolean.TRUE.equals(row.get("marked"))) {
            MARKED_FORMATS.add(Values.text(row, "format", ""));
        }
        if (Boolean.TRUE.equals(row.get("dated"))) {
            DATED.add(java);
            DATED_FORMATS.add(Values.text(row, "format", ""));
        }
    }
}
