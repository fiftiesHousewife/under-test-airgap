package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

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

    private static final List<DateTimeFormatter> FORMATS = Arrays.asList("yyyy-MM-dd", "dd MMMM yyyy", "d MMMM yyyy",
            "dd MMM yyyy", "dd/MM/yyyy", "MM/dd/yyyy", "dd-MM-yyyy", "dd.MM.yyyy", "yyyyMMdd", "yyyy/MM/dd")
            .stream().map(pattern -> DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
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
        values.values().stream().filter(SentDates::isDatePattern).findFirst()
                .ifPresent(pattern -> {
                    final DateTimeFormatter format = DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH);
                    values.replaceAll((name, value) -> written(value, format));
                });
    }

    private static boolean isDatePattern(final String value) {
        return value != null && DATE_PATTERN.matcher(value).matches()
                && Stream.of("y", "M", "d").allMatch(value::contains);
    }

    private static String written(final String value, final DateTimeFormatter format) {
        final Set<String> days = value == null || !formatOf(value).isPresent() ? Collections.emptySet() : of(value);
        return days.size() == 1 ? LocalDate.parse(days.iterator().next()).format(format) : value;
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
}
