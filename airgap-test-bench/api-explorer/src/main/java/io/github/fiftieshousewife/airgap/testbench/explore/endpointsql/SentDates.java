package io.github.fiftieshousewife.airgap.testbench.explore.endpointsql;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The days a parameter's text may be, in the formats applications commonly take, each written as ISO (2009-03-04); a
 * text such as 04/03/2009 may be either of two days. A date with a time is read for its day.
 */
public final class SentDates {

    private static final List<String> COMMON_PATTERNS = Arrays.asList("yyyy-MM-dd", "dd MMMM yyyy", "d MMMM yyyy",
            "dd MMM yyyy", "dd/MM/yyyy", "MM/dd/yyyy", "dd-MM-yyyy", "dd.MM.yyyy", "yyyyMMdd", "yyyy/MM/dd");
    private static final List<DateTimeFormatter> FORMATS = COMMON_PATTERNS.stream().map(SentDates::formatter)
            .collect(Collectors.toList());
    private static final int ISO_LENGTH = 10;
    private static final Pattern DATE_PATTERN = Pattern.compile("[yMd][yMd ./,-]{4,30}");

    private SentDates() {
    }

    /**
     * Writes each date a request holds in the date pattern it also holds, as {@code "dd MMMM yyyy"}, since an
     * application taking a date pattern as a field reads every date in the request by it. A day such as 04/03/2009,
     * which may be either of two days, and a date with a time, are left as they are.
     *
     * @param values the request's values by field, changed in place
     */
    public static void inSentPattern(final Map<String, String> values) {
        inSentPattern(values, Collections.emptySet());
    }

    /**
     * Writes each date a request holds in the date pattern it also holds, as {@link #inSentPattern(Map)} does, but
     * for the fields kept as they are, such as those the application's class reads only as ISO writes a date.
     *
     * @param values the request's values by field, changed in place
     * @param kept the fields whose dates are left as they are
     */
    public static void inSentPattern(final Map<String, String> values, final Set<String> kept) {
        values.values().stream().filter(SentDates::isDatePattern).findFirst()
                .ifPresent(pattern -> {
                    final DateTimeFormatter format = DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH);
                    values.replaceAll((name, value) -> kept.contains(name) ? value : written(value, format));
                });
    }

    private static boolean isDatePattern(final String value) {
        return value != null && DATE_PATTERN.matcher(value).matches()
                && Stream.of("y", "M", "d").allMatch(value::contains);
    }

    private static String written(final String value, final DateTimeFormatter format) {
        return patternOf(value).isPresent() ? LocalDate.parse(of(value).iterator().next()).format(format) : value;
    }

    /**
     * @param text a value sent
     * @return the pattern of the first format it is written in, if it is a date with no time that names one day
     */
    public static Optional<String> patternOf(final String text) {
        final String day = text == null ? "" : text.trim();
        if (day.isEmpty() || of(day).size() != 1) {
            return Optional.empty();
        }
        return COMMON_PATTERNS.stream().filter(pattern -> parsed(day, formatter(pattern)) != null).findFirst();
    }

    /**
     * @param text a date with no time that names one day
     * @param pattern a date pattern
     * @return the day written in the pattern; the text as it is if it isn't such a date
     */
    public static String rewritten(final String text, final String pattern) {
        return written(text, formatter(pattern));
    }

    /** @return the patterns of the formats applications commonly take dates in, the most common first */
    public static List<String> patterns() {
        return Collections.unmodifiableList(COMMON_PATTERNS);
    }

    private static DateTimeFormatter formatter(final String pattern) {
        return DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH);
    }

    // The format of the first kind a text is written in, if it is a date
    static Optional<DateTimeFormatter> formatOf(final String example) {
        final String text = example == null ? "" : example.trim();
        return FORMATS.stream().filter(format -> !text.isEmpty() && parsed(text, format) != null).findFirst();
    }

    static Set<String> of(final String sent) {
        final String day = sent.length() > ISO_LENGTH && sent.charAt(ISO_LENGTH) == 'T'
                ? sent.substring(0, ISO_LENGTH) : sent.trim();
        return FORMATS.stream().map(format -> parsed(day, format)).filter(Objects::nonNull)
                .map(LocalDate::toString).collect(Collectors.toSet());
    }

    private static LocalDate parsed(final String text, final DateTimeFormatter format) {
        try {
            return LocalDate.parse(text, format);
        } catch (DateTimeParseException notThisFormat) {
            return null;
        }
    }

    /**
     * @param today the run's date
     * @param value a value sent
     * @return whether it is the run's date, in whatever pattern it is written
     */
    public static boolean isOn(final LocalDate today, final String value) {
        return value != null && patternOf(value).map(pattern -> rewritten(today.toString(), pattern).equals(value))
                .orElse(false);
    }

    /**
     * @param today the run's date
     * @param sentDate a date sent, in its pattern
     * @return a week after the run's date written as the date sent is, for a date that must be later: later than
     *     another date sent the run's date, yet within the month or so an application allows a date to be ahead
     */
    public static Optional<String> weekAfter(final LocalDate today, final String sentDate) {
        return patternOf(sentDate).map(pattern -> rewritten(today.plusWeeks(1).toString(), pattern));
    }
}
