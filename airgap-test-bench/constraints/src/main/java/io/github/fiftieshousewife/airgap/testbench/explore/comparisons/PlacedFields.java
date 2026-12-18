package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The field each place in a create's code reads, learned from the create's tries: a comparison's line with what it
 * reads there, as a line can check the field's value and a flag of the code's own, or a statement's placeholder. A
 * place tied to one field by the value sent, as a marker sent once is, reads that field in every later try, whatever
 * value it holds then, a small number or one another field holds too. A place tied to two fields, as a shared helper
 * every number passes through is, is shared: it ties no field by place, and what it reads is tied by value alone, as
 * at a place no try tied.
 */
public final class PlacedFields {

    private final Map<String, String> fields = new HashMap<>();
    private final Set<String> shared = new HashSet<>();

    /**
     * @param comparisons the comparisons a try's request met
     * @param body the try's body, by each field's path
     */
    public void learn(final List<Comparison> comparisons, final Map<String, String> body) {
        comparisons.stream()
                .filter(each -> each.getOutcome().getAt() != null && !shared.contains(placeOf(each)))
                .forEach(each -> FieldOfComparison.byValue(each, body)
                        .ifPresent(path -> tie(placeOf(each), path)));
    }

    Optional<String> fieldOf(final Comparison comparison) {
        return comparison.getOutcome().getAt() == null ? Optional.empty() : fieldOf(placeOf(comparison));
    }

    // A comparison's line, its kind and what it read there, "null" for a value compared as it was passed: a flag the
    // code passes along is compared as a branch, its field's value by another kind
    private static String placeOf(final Comparison comparison) {
        return String.format(Locale.ROOT, "%s %s %s", comparison.getOutcome().getAt(), comparison.getKind(),
                comparison.getRead());
    }

    /**
     * @param place a place, as a lookup places a statement, or null for none
     * @return the one field the place was tied to, if any
     */
    public Optional<String> fieldOf(final String place) {
        return Optional.ofNullable(place).map(fields::get);
    }

    /**
     * @param place a place a try read a field at
     * @param path the field's path, tied to it by a value only that field was sent
     */
    public void tie(final String place, final String path) {
        final String tied = fields.putIfAbsent(place, path);
        if (tied != null && !tied.equals(path)) {
            fields.remove(place);
            shared.add(place);
        }
    }
}
