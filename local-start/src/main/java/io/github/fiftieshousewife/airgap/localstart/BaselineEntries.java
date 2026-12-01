package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.json.JsonText;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The entries of a baseline file (schema/airgap-baseline.schema.json), each written the same way however the file
 * spaces or orders them, so the build tools compare a run's entries with the project's as the agent reads them.
 */
public final class BaselineEntries {

    private BaselineEntries() {
    }

    /**
     * @param text a baseline file's text
     * @return its entries, each as {@code {"kind":...,"target":...}}
     * @throws IllegalArgumentException if it isn't JSON, so an update never writes over a file it couldn't read
     */
    public static Set<String> of(final String text) {
        final Object read = JsonText.parse(text);
        final Set<String> entries = new TreeSet<>();
        for (final Object entry : list(read)) {
            if (entry instanceof Map && ((Map<?, ?>) entry).get("kind") instanceof String
                    && ((Map<?, ?>) entry).get("target") instanceof String) {
                entries.add("{\"kind\":" + quoted((String) ((Map<?, ?>) entry).get("kind")) + ",\"target\":"
                        + quoted((String) ((Map<?, ?>) entry).get("target")) + "}");
            }
        }
        return entries;
    }

    private static List<?> list(final Object read) {
        final Object entries = read instanceof Map ? ((Map<?, ?>) read).get("baseline") : null;
        return entries instanceof List ? (List<?>) entries : Collections.emptyList();
    }

    /**
     * @param text any text
     * @return it as a JSON string
     */
    public static String quoted(final String text) {
        final StringBuilder out = new StringBuilder("\"");
        for (final char c : text.toCharArray()) {
            out.append(quoted(c));
        }
        return out.append('"').toString();
    }

    private static String quoted(final char c) {
        if (c == '"' || c == '\\') {
            return "\\" + c;
        }
        return c < ' ' ? String.format(java.util.Locale.ROOT, "\\u%04x", (int) c) : String.valueOf(c);
    }
}
