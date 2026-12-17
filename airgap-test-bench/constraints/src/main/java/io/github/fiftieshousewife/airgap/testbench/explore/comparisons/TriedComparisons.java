package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import lombok.Value;

/** The comparisons a try's request met, in order, and the places among them it passed (see {@link PassedPlaces}). */
@Value
public class TriedComparisons {

    List<Comparison> comparisons;
    Set<String> passed;

    /**
     * @param comparisons the comparisons a try's request met, with no earlier try to tell which it passed
     * @return them, with no place passed
     */
    public static TriedComparisons of(final List<Comparison> comparisons) {
        return new TriedComparisons(comparisons, Collections.emptySet());
    }

    boolean isPassed(final Comparison comparison) {
        return comparison.getOutcome().getAt() != null && passed.contains(comparison.getOutcome().getAt());
    }
}
