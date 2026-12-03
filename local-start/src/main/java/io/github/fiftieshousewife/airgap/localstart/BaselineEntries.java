package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.json.JsonText;
import io.github.fiftieshousewife.airgap.localstart.json.JsonWriting;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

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
        return list(JsonText.parse(text)).stream().map(BaselineEntries::written).filter(Objects::nonNull)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static List<?> list(final Object read) {
        final Object entries = read instanceof Map ? ((Map<?, ?>) read).get("baseline") : null;
        return entries instanceof List ? (List<?>) entries : Collections.emptyList();
    }

    // The entry as {"kind":...,"target":...}, or null if it lacks either as text
    private static String written(final Object entry) {
        final Map<?, ?> fields = entry instanceof Map ? (Map<?, ?>) entry : Collections.emptyMap();
        final Object kind = fields.get("kind");
        final Object target = fields.get("target");
        return kind instanceof String && target instanceof String ? "{\"kind\":" + JsonWriting.quoted((String) kind)
                + ",\"target\":" + JsonWriting.quoted((String) target) + "}" : null;
    }
}
