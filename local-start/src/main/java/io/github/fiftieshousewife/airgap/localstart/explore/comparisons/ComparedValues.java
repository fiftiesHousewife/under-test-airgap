package io.github.fiftieshousewife.airgap.localstart.explore.comparisons;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The values the application's code compared each of a try's fields with, by the last part of the field's name, read
 * from the comparisons its request met. A comparison is a field's when one of its values is the one value only that
 * field was sent, or else when the getter or field it read is named as the field is; the values it gives are those
 * the code compared the field's with, the items or constants it looked for it among, the other value of a boolean, or
 * each place of an array it read at the field's value. A value the field was sent is left out.
 */
public final class ComparedValues {

    private ComparedValues() {
    }

    /**
     * @param path a field's path, such as {@code rules[0].order}
     * @return the last part of its name, {@code order}
     */
    public static String lastPart(final String path) {
        return ComparedField.lastPart(path);
    }

    /**
     * @param comparisons the comparisons a try's request met
     * @param body the try's body, by each field's path
     * @param names the last parts of the create's fields' names
     * @return the values for each field the comparisons were of
     */
    public static Map<String, List<String>> of(final List<Comparison> comparisons, final Map<String, String> body,
            final Set<String> names) {
        final Map<String, Set<String>> found = new LinkedHashMap<>();
        for (final Comparison each : comparisons) {
            final Optional<ComparedField> field = ComparedField.byValue(each, body).map(Optional::of)
                    .orElseGet(() -> ComparedField.byRead(each, body, names));
            field.ifPresent(sent -> found.computeIfAbsent(sent.getName(), ignored -> new LinkedHashSet<>())
                    .addAll(Taken.of(each, sent.getValue())));
        }
        final Map<String, List<String>> values = new LinkedHashMap<>();
        found.forEach((name, taken) -> {
            if (!taken.isEmpty()) {
                values.put(name, Collections.unmodifiableList(new ArrayList<>(taken)));
            }
        });
        return values;
    }
}
