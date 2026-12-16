package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// The days a date's comparison with another shows its field may take. The probe holds no result, and the day sent is
// the one that failed, so it is the day just past the other date on the side the sent day isn't: the day after it
// for a day sent before it, the day before it for one sent after, both for the same day or a day the sent text isn't.
// Dates are ISO text, as the agent writes them; a date with a time is read for its day
final class DateSides {

    private static final List<String> KINDS = Arrays.asList("isBefore", "isAfter", "isEqual", "compareTo", "before",
            "after");
    private static final int DAY_LENGTH = 10;

    private DateSides() {
    }

    static boolean compares(final Comparison comparison) {
        return KINDS.contains(comparison.getKind());
    }

    static List<String> of(final Comparison comparison, final String sent) {
        final Optional<LocalDate> own = day(sent);
        final List<LocalDate> others = comparison.getValues().stream()
                .map(DateSides::day)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.toCollection(ArrayList::new));
        own.ifPresent(others::remove);
        return others.stream()
                .flatMap(other -> sides(other, own))
                .distinct()
                .map(LocalDate::toString)
                .collect(Collectors.toList());
    }

    private static Stream<LocalDate> sides(final LocalDate other, final Optional<LocalDate> own) {
        if (!own.isPresent() || own.get().isEqual(other)) {
            return Stream.of(other.plusDays(1), other.minusDays(1));
        }
        return Stream.of(own.get().isBefore(other) ? other.plusDays(1) : other.minusDays(1));
    }

    private static Optional<LocalDate> day(final String text) {
        if (text == null || text.length() < DAY_LENGTH) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.parse(text.substring(0, DAY_LENGTH)));
        } catch (DateTimeParseException notADay) {
            return Optional.empty();
        }
    }
}
