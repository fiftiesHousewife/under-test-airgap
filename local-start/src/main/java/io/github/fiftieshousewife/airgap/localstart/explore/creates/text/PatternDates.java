package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The run's date for each field a failure's sentence is about whose value doesn't read in a date pattern the try
 * sent in another field, which the sentence quotes, as "The parameter `transactionDate` is invalid based on the
 * dateFormat: `dd MMMM yyyy`" does, or names, as "not a valid month and day for the given 'monthDayFormat'" does: the
 * application reads the field with that pattern, so the field is sent the run's date written in it.
 */
public final class PatternDates {

    private static final Pattern SENTENCE = Pattern.compile("[\".!?\\n]+");
    private static final Pattern DATE_PATTERN = Pattern.compile("(?=.*M)(?=.*d)(?=.*[ .,/:-])[yMLdEHhmsSa .,/:'-]+");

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
        SENTENCE.splitAsStream(text).forEach(sentence -> patternIn(sentence, sent).ifPresent(pattern ->
                FailureText.subjects(sentence, sent.keySet(), sent::containsKey).stream()
                        .filter(field -> !reads(pattern, sent.get(field)))
                        .forEach(field -> given.putIfAbsent(field, pattern.format(today)))));
        return given;
    }

    // The first date pattern the sentence quotes or names the field of
    private static Optional<DateTimeFormatter> patternIn(final String sentence, final Map<String, String> sent) {
        return patternFields(sentence, sent).stream().map(field -> formatter(sent.get(field)))
                .filter(Optional::isPresent).map(Optional::get).findFirst();
    }

    /**
     * @param text the failure's text
     * @param sent the values the try sent, by field
     * @return the fields sent a date pattern the failure quotes or names them by, which are kept as they are, as the
     *     pattern is what the application reads the date with and not the fault
     */
    public static Set<String> patternFields(final String text, final Map<String, String> sent) {
        return sent.entrySet().stream().filter(each -> DATE_PATTERN.matcher(each.getValue()).matches()
                        && (text.contains(each.getValue()) || namesField(text, each.getKey())))
                .map(Map.Entry::getKey).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    // Whether the text names the field, quoted, as "for the given 'monthDayFormat'" does
    private static boolean namesField(final String text, final String field) {
        return text.contains("'" + field + "'") || text.contains("`" + field + "`");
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
            pattern.parse(value);
            return true;
        } catch (DateTimeParseException notADate) {
            return DATE_PATTERN.matcher(value).matches();
        }
    }
}
