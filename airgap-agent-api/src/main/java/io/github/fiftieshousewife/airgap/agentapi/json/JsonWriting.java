package io.github.fiftieshousewife.airgap.agentapi.json;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Writes a value JsonText read back as JSON text: objects, lists, text, numbers, true, false and null. */
public final class JsonWriting {

    private static final double WHOLE_LIMIT = 1e15;

    private JsonWriting() {
    }

    /**
     * @param value a value as JsonText reads one: a map, a list, text, a number, a boolean or null
     * @return it as JSON text
     */
    public static String of(final Object value) {
        final StringBuilder out = new StringBuilder();
        write(value, out);
        return out.toString();
    }

    /**
     * @param text any text
     * @return it as a JSON string
     */
    public static String quoted(final String text) {
        final StringBuilder out = new StringBuilder("\"");
        for (final char c : text.toCharArray()) {
            out.append(escaped(c));
        }
        return out.append('"').toString();
    }

    private static String escaped(final char c) {
        if (c == '"' || c == '\\') {
            return "\\" + c;
        }
        return c < ' ' ? String.format(Locale.ROOT, "\\u%04x", (int) c) : String.valueOf(c);
    }

    private static void write(final Object value, final StringBuilder out) {
        if (value instanceof Map) {
            writeObject((Map<?, ?>) value, out);
        } else if (value instanceof List) {
            writeList((List<?>) value, out);
        } else {
            out.append(scalar(value));
        }
    }

    // A whole number without a point, as it was most likely written: 1, not 1.0; a number JSON can't hold, such as
    // NaN, as null; null, a boolean or another number as is; anything else, a date or an enum, as its text, quoted
    private static String scalar(final Object value) {
        if (value instanceof Double || value instanceof Float) {
            return decimal(((Number) value).doubleValue());
        }
        return isWrittenAsIs(value) ? String.valueOf(value) : quoted(value.toString());
    }

    private static boolean isWrittenAsIs(final Object value) {
        return value == null || value instanceof Boolean || value instanceof Number;
    }

    private static String decimal(final double number) {
        if (Double.isNaN(number) || Double.isInfinite(number)) {
            return "null";
        }
        final boolean whole = Double.compare(number, Math.rint(number)) == 0 && Math.abs(number) < WHOLE_LIMIT;
        return whole ? String.valueOf((long) number) : String.valueOf(number);
    }

    private static void writeObject(final Map<?, ?> object, final StringBuilder out) {
        out.append('{');
        String separator = "";
        for (final Map.Entry<?, ?> entry : object.entrySet()) {
            out.append(separator).append(quoted(String.valueOf(entry.getKey()))).append(':');
            write(entry.getValue(), out);
            separator = ",";
        }
        out.append('}');
    }

    private static void writeList(final List<?> list, final StringBuilder out) {
        out.append('[');
        String separator = "";
        for (final Object item : list) {
            out.append(separator);
            write(item, out);
            separator = ",";
        }
        out.append(']');
    }
}
