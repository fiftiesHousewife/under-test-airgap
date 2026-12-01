package io.github.fiftieshousewife.airgap.localstart.json;

import io.github.fiftieshousewife.airgap.localstart.BaselineEntries;
import java.util.List;
import java.util.Map;

/** Writes a value JsonText read back as JSON text: objects, lists, text, numbers, true, false and null. */
public final class JsonWriting {

    private static final double WHOLE_LIMIT = 1e15;

    private JsonWriting() {
    }

    public static String of(final Object value) {
        final StringBuilder out = new StringBuilder();
        write(value, out);
        return out.toString();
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

    // Text quoted; a whole number without a point, as it was most likely written: 1, not 1.0; anything else as is
    private static String scalar(final Object value) {
        if (value instanceof String) {
            return BaselineEntries.quoted((String) value);
        }
        if (value instanceof Double) {
            final double number = (Double) value;
            final boolean whole = Double.compare(number, Math.rint(number)) == 0 && Math.abs(number) < WHOLE_LIMIT;
            return whole ? String.valueOf((long) number) : String.valueOf(number);
        }
        return String.valueOf(value);
    }

    private static void writeObject(final Map<?, ?> object, final StringBuilder out) {
        out.append('{');
        String separator = "";
        for (final Map.Entry<?, ?> entry : object.entrySet()) {
            out.append(separator).append(BaselineEntries.quoted(String.valueOf(entry.getKey()))).append(':');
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
