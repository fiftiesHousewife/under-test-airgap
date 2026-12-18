package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import io.github.fiftieshousewife.airgap.testbench.openapi.errors.FieldPaths;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The field of a try's body a comparison was of: the one field sent one of its values, or else the one field whose
// last part the getter or field it read names
final class FieldOfComparison {

    private static final List<String> BOOLEANS = Arrays.asList("true", "false");
    private static final Pattern SMALL_NUMBER = Pattern.compile("-?\\d{1,2}");

    private FieldOfComparison() {
    }

    // The field its place was tied to on an earlier try, if the body sends it; else the field by value or by its read.
    // A comparison of a value read by a getter of a property the body lacks is no field's by place either, as a check
    // of the request's own state is on the line that compares the field
    static Optional<String> pathOf(final Comparison comparison, final TriedComparisons tried,
            final Map<String, String> body) {
        final Optional<String> placed = tried.getPlaces().fieldOf(comparison)
                .filter(body::containsKey)
                .filter(ignored -> !readsAnotherProperty(comparison, body));
        return placed.isPresent() ? placed : byValue(comparison, body).map(Optional::of)
                .orElseGet(() -> byRead(comparison, body));
    }

    // The path of the one field sent one of the comparison's values. A comparison of a value read by a getter of a
    // property the body lacks is that property's, whatever value it holds; and true or false, or a whole number below
    // 100, which code compares everywhere, as a loop compares its counter, ties a comparison to no field
    static Optional<String> byValue(final Comparison comparison, final Map<String, String> body) {
        if (readsAnotherProperty(comparison, body)) {
            return Optional.empty();
        }
        for (final String value : comparison.getValues()) {
            final List<String> fields = matchable(value) ? body.entrySet().stream()
                    .filter(field -> value.equals(field.getValue()))
                    .map(Map.Entry::getKey)
                    .collect(Collectors.toList()) : Collections.emptyList();
            if (fields.size() == 1) {
                return Optional.of(fields.get(0));
            }
        }
        return Optional.empty();
    }

    private static boolean matchable(final String value) {
        return value != null && !value.isEmpty() && !BOOLEANS.contains(value) && !SMALL_NUMBER.matcher(value).matches();
    }

    private static boolean readsAnotherProperty(final Comparison comparison, final Map<String, String> body) {
        final String read = comparison.getRead();
        return read != null && ComparedField.isGetter(read) && body.keySet().stream()
                .noneMatch(path -> FieldPaths.lastName(path).equals(ComparedField.property(read)));
    }

    private static Optional<String> byRead(final Comparison comparison, final Map<String, String> body) {
        if (comparison.getRead() == null) {
            return Optional.empty();
        }
        final String name = ComparedField.property(comparison.getRead());
        final List<String> fields = body.keySet().stream().filter(path -> FieldPaths.lastName(path).equals(name))
                .collect(Collectors.toList());
        return fields.size() == 1 ? Optional.of(fields.get(0)) : Optional.empty();
    }
}
