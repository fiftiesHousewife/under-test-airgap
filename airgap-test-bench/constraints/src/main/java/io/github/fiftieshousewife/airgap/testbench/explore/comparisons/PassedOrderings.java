package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

// The values a field's orderings in one try offer: code that stops at the first check its value fails, as a date
// checked against today and then against a client's activation is, failed only the last ordering it made of the
// field and passed each before it. So the values past the last one (see OrderedSides) are offered, of those on the
// side the value sent was of each ordering before it. Where none is, as code that checks every rule before it throws
// may have failed an earlier ordering and passed the last, the values past each ordering are offered
final class PassedOrderings {

    private PassedOrderings() {
    }

    static List<String> offered(final List<Comparison> orderings, final String sent) {
        final List<Comparison> passed = orderings.subList(0, orderings.size() - 1);
        final List<String> offered = OrderedSides.of(orderings.get(orderings.size() - 1), sent).stream()
                .filter(value -> passed.stream().allMatch(ordering -> sameSide(ordering, sent, value)))
                .collect(Collectors.toList());
        return offered.isEmpty() ? pastEach(orderings, sent) : offered;
    }

    private static List<String> pastEach(final List<Comparison> orderings, final String sent) {
        return orderings.stream()
                .flatMap(ordering -> OrderedSides.of(ordering, sent).stream())
                .distinct()
                .collect(Collectors.toList());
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
