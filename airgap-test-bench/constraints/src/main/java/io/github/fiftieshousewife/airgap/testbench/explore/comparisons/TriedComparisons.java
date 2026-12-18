package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import java.util.Collections;
import java.util.List;
import lombok.Value;

/**
 * The comparisons a try's request met, in order; the places among them an earlier try got past (see {@link
 * PassedPlaces}); and the field each place compares, learned from the create's tries (see {@link PlacedFields}).
 */
@Value
public class TriedComparisons {

    List<Comparison> comparisons;
    PassedPlaces passed;
    PlacedFields places;

    /**
     * @param comparisons the comparisons a try's request met, with no earlier try to tell which it passed
     * @return them, with no place passed
     */
    public static TriedComparisons of(final List<Comparison> comparisons) {
        return new TriedComparisons(comparisons, PassedPlaces.NONE, new PlacedFields());
    }

    // Whether an earlier try got past the comparison's place the same way
    boolean isPassed(final Comparison comparison) {
        return comparison.getOutcome().getPlace() != null
                && passed.getSame().contains(comparison.getOutcome().getPlace());
    }

    // The values an earlier try that came out otherwise at the comparison's place sent there and got past with; none
    // where no earlier try did
    List<String> gotPastWith(final Comparison comparison) {
        return comparison.getOutcome().getPlace() == null ? Collections.emptyList()
                : passed.getOtherwise().getOrDefault(comparison.getOutcome().getPlace(), Collections.emptyList());
    }

    // Whether no earlier try got past the comparison's place, either way
    boolean isOpen(final Comparison comparison) {
        return !isPassed(comparison) && gotPastWith(comparison).isEmpty();
    }
}
