package io.github.fiftieshousewife.airgap.agent;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Builds one JSON object, field by field. The agent can't depend on a JSON library, since it would share the JVM
 * with the project's own copy.
 */
public final class Json {

    private final StringBuilder out = new StringBuilder("{");

    /**
     * Adds a text field; a {@code null} value leaves the field out.
     *
     * @param name the field's name
     * @param value its value, or {@code null}
     * @return this object
     */
    public Json field(final String name, final String value) {
        if (value != null) {
            name(name).append(quote(value));
        }
        return this;
    }

    /**
     * Adds a whole-number field.
     *
     * @param name the field's name
     * @param value the number, written without quotes
     * @return this object
     */
    public Json number(final String name, final long value) {
        name(name).append(value);
        return this;
    }

    // Adds an object field; null leaves the field out.
    // Takes name, the field's name; and value, the nested object, or null. Returns this object.
    Json object(final String name, final Json value) {
        if (value != null) {
            name(name).append(value);
        }
        return this;
    }

    /**
     * Adds a field that is {@code true}; {@code false} leaves the field out.
     *
     * @param name the field's name
     * @param value whether to add it
     * @return this object
     */
    public Json flag(final String name, final boolean value) {
        if (value) {
            name(name).append("true");
        }
        return this;
    }

    /**
     * Adds an array of text; an empty list, or {@code null}, leaves the field out; a
     * {@code null} text is written as {@code null}.
     *
     * @param name the field's name
     * @param values the texts, each quoted in the array
     * @return this object
     */
    public Json array(final String name, final List<String> values) {
        if (values != null && !values.isEmpty()) {
            appendArray(name(name), values);
        }
        return this;
    }

    /**
     * Adds an array of whole numbers, written even when empty.
     *
     * @param name the field's name
     * @param values the numbers, in order
     * @return this object
     */
    public Json numbers(final String name, final List<Integer> values) {
        name(name).append(values.stream().map(String::valueOf).collect(Collectors.joining(",", "[", "]")));
        return this;
    }

    /**
     * Adds an array of objects; an empty list, or {@code null}, leaves the field out.
     *
     * @param name the field's name
     * @param values the objects, in order
     * @return this object
     */
    public Json objects(final String name, final List<Json> values) {
        if (values != null && !values.isEmpty()) {
            name(name).append(values.stream().map(Json::toString).collect(Collectors.joining(",", "[", "]")));
        }
        return this;
    }

    private StringBuilder name(final String name) {
        return out.append(out.length() > 1 ? "," : "").append(quote(name)).append(':');
    }

    /**
     * @param value a text
     * @return the text in double quotes, with quotes, backslashes and control characters escaped
     */
    public static String quote(final String value) {
        final StringBuilder quoted = new StringBuilder(value.length() + 2).append('"');
        for (int i = 0; i < value.length(); i++) {
            quoted.append(escape(value.charAt(i)));
        }
        return quoted.append('"').toString();
    }

    // A quote, a backslash, a line end or a tab is written with a backslash; any other control character as \\uXXXX.
    private static String escape(final char c) {
        final int named = "\"\\\n\r\t".indexOf(c);
        if (named >= 0) {
            return "\\" + "\"\\nrt".charAt(named);
        }
        return c < 0x20 ? String.format(Locale.ROOT, "\\u%04x", (int) c) : String.valueOf(c);
    }

    /** @return the texts as a JSON array, a null as null */
    public static String arrayOf(final List<String> values) {
        final StringBuilder out = new StringBuilder();
        appendArray(out, values);
        return out.toString();
    }

    @Override
    public String toString() {
        return out + "}";
    }

    private static void appendArray(final StringBuilder out, final List<String> values) {
        out.append('[');
        for (int i = 0; i < values.size(); i++) {
            out.append(i == 0 ? "" : ",").append(values.get(i) == null ? "null" : quote(values.get(i)));
        }
        out.append(']');
    }
}
