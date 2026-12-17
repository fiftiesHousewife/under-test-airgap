package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

// The values a field's orderings in one try offer: those past each ordering the try didn't pass (see OrderedSides),
// of those on the side the value sent was of each ordering it did pass, so a value that clears one check keeps
// clearing those the try got past. Where none is, the values past each ordering not passed. An ordering passed gives
// none of its own
final class PassedOrderings {

    private PassedOrderings() {
    }

    static List<String> offered(final List<Comparison> orderings, final TriedComparisons tried, final String sent) {
        final List<Comparison> passed = orderings.stream().filter(tried::isPassed).collect(Collectors.toList());
        final List<String> pastEach = orderings.stream()
                .filter(ordering -> !tried.isPassed(ordering))
                .flatMap(ordering -> OrderedSides.of(ordering, sent).stream())
                .distinct()
                .collect(Collectors.toList());
        final List<String> offered = pastEach.stream()
                .filter(value -> passed.stream().allMatch(ordering -> sameSide(ordering, sent, value)))
                .collect(Collectors.toList());
        return offered.isEmpty() ? pastEach : offered;
    }

    // Whether the value is on the side of each other value the ordering compared that the value sent was on
    private static boolean sameSide(final Comparison ordering, final String sent, final String value) {
        return ordering.getValues().stream()
                .filter(Objects::nonNull)
                .filter(other -> !other.equals(sent))
                .allMatch(other -> side(sent, other).equals(side(value, other)) || !side(sent, other).isPresent());
    }

    private static Optional<Integer> side(final String value, final String other) {
        final Optional<Integer> days = OrderedSides.day(value)
                .flatMap(day -> OrderedSides.day(other).map(day::compareTo));
        return days.isPresent() ? days.map(Integer::signum) : numberSide(value, other);
    }

    private static Optional<Integer> numberSide(final String value, final String other) {
        try {
            return Optional.of(new BigDecimal(value).compareTo(new BigDecimal(other)));
        } catch (NumberFormatException notNumbers) {
            return Optional.empty();
        }
    }
}
