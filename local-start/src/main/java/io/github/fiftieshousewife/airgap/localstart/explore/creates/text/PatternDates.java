package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The run's date for each field a failure's sentences are about whose value doesn't read in a date pattern the try
 * sent in another field and the failure quotes, as "The parameter `transactionDate` is invalid based on the
 * dateFormat: `dd MMMM yyyy`" does: the application reads the field with that pattern, so the field is sent the run's
 * date written in it.
 */
public final class PatternDates {

    private static final Pattern DATE_PATTERN = Pattern.compile("(?=.*y)(?=.*M)(?=.*d)[yMLdEHhmsSa .,/:'-]+");

    private PatternDates() {
    }

    /**
     * @param text the failure's text
     * @param sent the values the try sent, by field
     * @param today the run's date
     * @return the date each field is given, written in the pattern, by field
     */
    public static Map<String, String> of(final String text, final Map<String, String> sent, final LocalDate today) {
        final Map<String, String> given = new LinkedHashMap<>();
        sent.values().stream().filter(value -> text.contains(value) && DATE_PATTERN.matcher(value).matches())
                .map(PatternDates::formatter).filter(Optional::isPresent).map(Optional::get).findFirst()
                .ifPresent(pattern -> FailureText.subjects(text, sent.keySet(), sent::containsKey).stream()
                        .filter(field -> !reads(pattern, sent.get(field)))
                        .forEach(field -> given.put(field, pattern.format(today))));
        return given;
    }

    private static Optional<DateTimeFormatter> formatter(final String pattern) {
        try {
            return Optional.of(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH));
        } catch (IllegalArgumentException notAPattern) {
            return Optional.empty();
        }
    }

    // Whether the value reads as a date in the pattern, or is the pattern itself, which another field sent
    private static boolean reads(final DateTimeFormatter pattern, final String value) {
        try {
            LocalDate.parse(value, pattern);
            return true;
        } catch (DateTimeParseException notADate) {
            return DATE_PATTERN.matcher(value).matches();
        }
    }
}
