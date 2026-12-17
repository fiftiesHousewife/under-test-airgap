package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The field each place in a create's code compares, learned from the create's tries: a place whose comparison was
 * tied to one field by the value sent, as a marker sent once is, compares that field in every later try, whatever
 * value it holds then, a small number or one another field holds too. A place tied to two fields, as a shared helper
 * every number passes through is, is shared: it ties no field by place, and each of its comparisons is tied by value
 * alone, as one at a place no try tied is.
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
                .filter(each -> each.getOutcome().getAt() != null && !shared.contains(each.getOutcome().getAt()))
                .forEach(each -> FieldOfComparison.byValue(each, body).ifPresent(path -> tie(each, path)));
    }

    Optional<String> fieldOf(final Comparison comparison) {
        return Optional.ofNullable(comparison.getOutcome().getAt()).map(fields::get);
    }

    private void tie(final Comparison comparison, final String path) {
        final String place = comparison.getOutcome().getAt();
        final String tied = fields.putIfAbsent(place, path);
        if (tied != null && !tied.equals(path)) {
            fields.remove(place);
            shared.add(place);
        }
    }
}
