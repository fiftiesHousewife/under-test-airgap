package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// The values a comparison that orders its field with another value shows it may take: a date's with another date, or
// compareTo of two dates or two numbers. The probe holds no result, and the value sent is the one that failed, so it
// is the value just past the other on the side the sent one isn't: the next day or the next step of the numbers'
// last place after it for a value sent before it, the one before it for a value sent after, both for an equal value
// or one that can't be read. Dates are ISO text, as the agent writes them; a date with a time is read for its day
final class OrderedSides {

    private static final List<String> DATED = Arrays.asList("isBefore", "isAfter", "isEqual", "before", "after");
    private static final List<String> ORDERING = Arrays.asList("compareTo", "compareToIgnoreCase");
    private static final Pattern NUMBER = Pattern.compile("-?\\d{1,18}(\\.\\d{1,18})?");
    private static final int DAY_LENGTH = 10;

    private OrderedSides() {
    }

    static boolean compares(final Comparison comparison) {
        return DATED.contains(comparison.getKind()) || ORDERING.contains(comparison.getKind())
                && comparison.getValues().stream().allMatch(value -> day(value).isPresent() || isNumber(value));
    }

    static List<String> of(final Comparison comparison, final String sent) {
        final boolean dated = comparison.getValues().stream().anyMatch(value -> day(value).isPresent());
        return dated ? sides(comparison.getValues(), sent, new Line<>(OrderedSides::day, day -> day.plusDays(1),
                day -> day.minusDays(1))) : numberSides(comparison.getValues(), sent);
    }

    private static List<String> numberSides(final List<String> values, final String sent) {
        final BigDecimal step = BigDecimal.ONE.movePointLeft(values.stream()
                .filter(OrderedSides::isNumber)
                .mapToInt(value -> new BigDecimal(value).scale())
                .max()
                .orElse(0));
        final Line<BigDecimal> numbers = new Line<>(
                value -> isNumber(value) ? Optional.of(new BigDecimal(value)) : Optional.empty(),
                number -> number.add(step), number -> number.subtract(step));
        return sides(values, sent, numbers).stream()
                .map(number -> new BigDecimal(number).toPlainString())
                .collect(Collectors.toList());
    }

    private static <T extends Comparable<? super T>> List<String> sides(final List<String> values, final String sent,
            final Line<T> line) {
        final Optional<T> own = Optional.ofNullable(sent).flatMap(line.read);
        final List<T> others = values.stream()
                .map(line.read)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.toCollection(ArrayList::new));
        own.ifPresent(others::remove);
        return others.stream()
                .flatMap(other -> past(other, own, line))
                .distinct()
                .map(String::valueOf)
                .collect(Collectors.toList());
    }

    private static <T extends Comparable<? super T>> Stream<T> past(final T other, final Optional<T> own,
            final Line<T> steps) {
        final int side = own.map(value -> Integer.signum(value.compareTo(other))).orElse(0);
        if (side == 0) {
            return Stream.of(steps.next.apply(other), steps.previous.apply(other));
        }
        return Stream.of(side < 0 ? steps.next.apply(other) : steps.previous.apply(other));
    }

    // Which side of the other the value is, as a sign: by their days where both are dates, else as numbers; none
    // where they can't be read
    static Optional<Integer> side(final String value, final String other) {
        final Optional<Integer> days = day(value).flatMap(day -> day(other).map(day::compareTo));
        if (days.isPresent()) {
            return days.map(Integer::signum);
        }
        return isNumber(value) && isNumber(other)
                ? Optional.of(new BigDecimal(value).compareTo(new BigDecimal(other))) : Optional.empty();
    }

    private static boolean isNumber(final String value) {
        return value != null && NUMBER.matcher(value).matches();
    }

    static Optional<LocalDate> day(final String text) {
        if (text == null || text.length() < DAY_LENGTH) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.parse(text.substring(0, DAY_LENGTH)));
        } catch (DateTimeParseException notADay) {
            return Optional.empty();
        }
    }

    // How values of one kind are read from text and stepped past one another
    private static final class Line<T> {

        private final Function<String, Optional<T>> read;
        private final UnaryOperator<T> next;
        private final UnaryOperator<T> previous;

        Line(final Function<String, Optional<T>> read, final UnaryOperator<T> next, final UnaryOperator<T> previous) {
            this.read = read;
            this.next = next;
            this.previous = previous;
        }
    }
}
