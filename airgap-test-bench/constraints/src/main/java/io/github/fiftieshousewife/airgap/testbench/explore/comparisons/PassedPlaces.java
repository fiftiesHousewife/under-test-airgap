package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The places of a try's comparisons that it passed: where an earlier try of the same create came out the same way and
 * then went on to a comparison this try never reached. Code that stops at a failed check reaches nothing past it, so
 * a check an earlier try got past with the same outcome isn't where this try failed, and its values aren't values to
 * try. A place is a comparison's {@code class.method:line}; a record the agent kept no place or outcome for passes
 * none.
 */
public final class PassedPlaces {

    private PassedPlaces() {
    }

    /**
     * @param now the comparisons the try's request met, in order
     * @param earlier the comparisons each earlier try of the same create met
     * @return the places in {@code now} an earlier try got past with the same outcome
     */
    public static Set<String> of(final List<Comparison> now, final List<List<Comparison>> earlier) {
        final Set<String> reached = places(now);
        return now.stream()
                .filter(PassedPlaces::isPlaced)
                .filter(each -> earlier.stream().anyMatch(other -> gotPast(other, each, reached)))
                .map(each -> each.getOutcome().getAt())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    // Whether the earlier try came out at the comparison's place as it did, and later reached a place it didn't
    private static boolean gotPast(final List<Comparison> other, final Comparison comparison,
            final Set<String> reached) {
        final int last = lastAt(other, comparison.getOutcome().getAt());
        return last >= 0
                && Objects.equals(comparison.getOutcome().getResult(), other.get(last).getOutcome().getResult())
                && !reached.containsAll(places(other.subList(last + 1, other.size())));
    }

    private static int lastAt(final List<Comparison> comparisons, final String place) {
        int last = -1;
        for (int at = 0; at < comparisons.size(); at++) {
            if (place.equals(comparisons.get(at).getOutcome().getAt())) {
                last = at;
            }
        }
        return last;
    }

    private static boolean isPlaced(final Comparison comparison) {
        return comparison.getOutcome().getAt() != null && comparison.getOutcome().getResult() != null;
    }

    private static Set<String> places(final List<Comparison> comparisons) {
        final Set<String> places = new HashSet<>();
        comparisons.stream()
                .map(each -> each.getOutcome().getAt())
                .filter(Objects::nonNull)
                .forEach(places::add);
        return places;
    }
}
