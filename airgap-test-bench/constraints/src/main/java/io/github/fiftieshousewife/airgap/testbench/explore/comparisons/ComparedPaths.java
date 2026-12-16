package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The values the application's code compared each of a try's fields with, by the field's whole path, so two nested
 * fields with the same last part stay apart. A comparison is a field's when one of its values is the one value only
 * that field was sent, or else when the getter or field it read is named as the last part of exactly one field's path.
 * The values are those {@link ComparedValues} gives, the value sent left out.
 */
public final class ComparedPaths {

    private ComparedPaths() {
    }

    /**
     * @param comparisons the comparisons a try's request met
     * @param body the try's body, by each field's path
     * @return the values for each field's path the comparisons were of
     */
    public static Map<String, List<String>> of(final List<Comparison> comparisons, final Map<String, String> body) {
        final Map<String, Set<String>> found = new LinkedHashMap<>();
        for (final Comparison each : comparisons) {
            final Optional<String> path = byValue(each, body).map(Optional::of).orElseGet(() -> byRead(each, body));
            path.ifPresent(field -> found.computeIfAbsent(field, ignored -> new LinkedHashSet<>())
                    .addAll(Taken.of(each, body.get(field))));
        }
        final Map<String, List<String>> values = new LinkedHashMap<>();
        found.forEach((field, taken) -> {
            if (!taken.isEmpty()) {
                values.put(field, Collections.unmodifiableList(new ArrayList<>(taken)));
            }
        });
        return values;
    }

    // The path of the one field sent one of the comparison's values
    static Optional<String> byValue(final Comparison comparison, final Map<String, String> body) {
        for (final String value : comparison.getValues()) {
            final List<String> fields = value == null || value.isEmpty() ? Collections.emptyList()
                    : body.entrySet().stream().filter(field -> value.equals(field.getValue()))
                    .map(Map.Entry::getKey).collect(Collectors.toList());
            if (fields.size() == 1) {
                return Optional.of(fields.get(0));
            }
        }
        return Optional.empty();
    }

    private static Optional<String> byRead(final Comparison comparison, final Map<String, String> body) {
        if (comparison.getRead() == null) {
            return Optional.empty();
        }
        final String name = ComparedField.property(comparison.getRead());
        final List<String> fields = body.keySet().stream().filter(path -> ComparedField.lastPart(path).equals(name))
                .collect(Collectors.toList());
        return fields.size() == 1 ? Optional.of(fields.get(0)) : Optional.empty();
    }
}
