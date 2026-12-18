package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Value;

/**
 * The places of a try's comparisons an earlier try of the same create got past: it reached the place, then went on to
 * a comparison this try never reached. Code that stops at a failed check reaches nothing past it, so the earlier try
 * passed the check there. Where it came out the same way as this try, the check isn't where this try failed, and its
 * values aren't values to try. Where it came out otherwise, the value the earlier try sent there is the side that got
 * past, and is the value to try. A place is one comparison of the code (see Outcome#getPlace); a record the agent kept
 * no place or outcome for is got past by none.
 */
@Value
public class PassedPlaces {

    public static final PassedPlaces NONE = new PassedPlaces(Collections.emptySet(), Collections.emptyMap());

    Set<String> same;
    Map<String, List<String>> otherwise;

    /**
     * @param now the comparisons the try's request met, in order
     * @param earlier the comparisons each earlier try of the same create met
     * @return the places in {@code now} an earlier try got past the same way, and, of the others, those one got past
     *     otherwise, each with the values it sent there
     */
    public static PassedPlaces of(final List<Comparison> now, final List<List<Comparison>> earlier) {
        final Set<String> reached = places(now);
        final Set<String> same = now.stream()
                .filter(each -> gotPast(earlier, each, reached).stream().anyMatch(past -> isSame(each, past)))
                .map(each -> each.getOutcome().getPlace())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        final Map<String, List<String>> otherwise = new LinkedHashMap<>();
        now.stream()
                .filter(each -> !same.contains(each.getOutcome().getPlace()))
                .forEach(each -> gotPast(earlier, each, reached).stream()
                        .map(past -> sentOnlyIn(past, each))
                        .filter(values -> !values.isEmpty())
                        .findFirst()
                        .ifPresent(values -> otherwise.putIfAbsent(each.getOutcome().getPlace(), values)));
        return new PassedPlaces(same, otherwise);
    }

    // The comparison at the place in each earlier try that went on, after its last time there, to a place not reached
    private static List<Comparison> gotPast(final List<List<Comparison>> earlier, final Comparison comparison,
            final Set<String> reached) {
        if (!isPlaced(comparison)) {
            return Collections.emptyList();
        }
        return earlier.stream()
                .map(other -> pastIn(other, comparison.getOutcome().getPlace(), reached))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.toList());
    }

    private static Optional<Comparison> pastIn(final List<Comparison> other, final String place,
            final Set<String> reached) {
        final int last = lastAt(other, place);
        return last >= 0 && !reached.containsAll(places(other.subList(last + 1, other.size())))
                ? Optional.of(other.get(last)) : Optional.empty();
    }

    private static boolean isSame(final Comparison now, final Comparison past) {
        return Objects.equals(now.getOutcome().getResult(), past.getOutcome().getResult());
    }

    // The values the earlier comparison held that this one doesn't: what the earlier try sent, as both hold the
    // constants the code compared with
    private static List<String> sentOnlyIn(final Comparison past, final Comparison now) {
        return past.getValues().stream()
                .filter(Objects::nonNull)
                .filter(value -> !now.getValues().contains(value))
                .distinct()
                .collect(Collectors.toList());
    }

    private static int lastAt(final List<Comparison> comparisons, final String place) {
        int last = -1;
        for (int at = 0; at < comparisons.size(); at++) {
            if (place.equals(comparisons.get(at).getOutcome().getPlace())) {
                last = at;
            }
        }
        return last;
    }

    private static boolean isPlaced(final Comparison comparison) {
        return comparison.getOutcome().getPlace() != null && comparison.getOutcome().getResult() != null;
    }

    private static Set<String> places(final List<Comparison> comparisons) {
        final Set<String> places = new HashSet<>();
        comparisons.stream()
                .map(each -> each.getOutcome().getPlace())
                .filter(Objects::nonNull)
                .forEach(places::add);
        return places;
    }
}
