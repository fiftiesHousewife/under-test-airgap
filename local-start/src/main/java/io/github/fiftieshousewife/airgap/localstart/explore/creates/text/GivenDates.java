package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SentDates;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The dates a failure's text gives fields: the day halfway through a range it states, as "Date of birth must be
 * between 1916-12-13 and 2010-12-13" does, for the field its words before the range name; and a week after the run's
 * date, or before it, for a field a validator says must be in the future or the past, as Bean Validation's
 * "startTime: must be a future date" does by the field's path. Each is written as the field's value was: in its
 * date pattern, with its time of day kept, else as ISO.
 */
public final class GivenDates {

    private static final Pattern FULL_STOP = Pattern.compile("\\.$");
    private static final Pattern RANGE = Pattern.compile("\\bmust be between ([\\w/.-]+) and ([\\w/.-]+)");
    private static final Pattern DIRECTION = Pattern.compile(
            "([\\w.\\[\\]]+): must be (?:a |in the )?(future|past)\\b");
    private static final Pattern INDEX = Pattern.compile("\\[\\d+]");
    private static final String SUBJECT_ENDS = ".\n,;:\"{";
    private static final int ISO_LENGTH = 10;

    private GivenDates() {
    }

    /**
     * @param text the failure's text
     * @param sent the values the try sent, by field
     * @param today the run's date
     * @return the date each field is given, by field
     */
    public static Map<String, String> of(final String text, final Map<String, String> sent, final LocalDate today) {
        final Map<String, String> given = new LinkedHashMap<>();
        inRanges(text, sent, given);
        final Matcher direction = DIRECTION.matcher(text);
        while (direction.find()) {
            final LocalDate day = "future".equals(direction.group(2)) ? today.plusWeeks(1)
                    : today.minusWeeks(1);
            atPath(direction.group(1), sent.keySet())
                    .ifPresent(field -> given.putIfAbsent(field, written(sent.get(field), day)));
        }
        return given;
    }

    private static void inRanges(final String text, final Map<String, String> sent, final Map<String, String> given) {
        final Matcher range = RANGE.matcher(text);
        while (range.find()) {
            final Optional<LocalDate> from = day(range.group(1));
            final Optional<LocalDate> to = day(FULL_STOP.matcher(range.group(2)).replaceAll(""));
            final Set<String> named = FailureText.firstNamed(subjectBefore(text, range.start()), sent.keySet());
            if (from.isPresent() && to.isPresent() && named.size() == 1) {
                final String field = named.iterator().next();
                given.putIfAbsent(field, written(sent.get(field),
                        from.get().plusDays(ChronoUnit.DAYS.between(from.get(), to.get()) / 2)));
            }
        }
    }

    // The words before a range, back to the start of their sentence or the quote they are in
    private static String subjectBefore(final String text, final int end) {
        int start = -1;
        for (final char each : SUBJECT_ENDS.toCharArray()) {
            start = Math.max(start, text.lastIndexOf(each, end - 1));
        }
        return text.substring(start + 1, end);
    }

    // The field a validator's path ends with, its list indexes aside
    private static Optional<String> atPath(final String path, final Collection<String> fields) {
        final String plain = INDEX.matcher(path).replaceAll("");
        return fields.stream().filter(field -> {
            final String name = INDEX.matcher(field).replaceAll("");
            return plain.equals(name) || plain.endsWith("." + name);
        }).max((one, other) -> Integer.compare(one.length(), other.length()));
    }

    private static Optional<LocalDate> day(final String text) {
        return SentDates.patternOf(text).map(pattern -> LocalDate.parse(text.trim(),
                DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH)));
    }

    private static String written(final String value, final LocalDate day) {
        if (value != null && value.length() > ISO_LENGTH && value.charAt(ISO_LENGTH) == 'T') {
            return day + value.substring(ISO_LENGTH);
        }
        return SentDates.patternOf(value).map(pattern -> SentDates.rewritten(day.toString(), pattern))
                .orElse(day.toString());
    }
}
