package io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Dates as a body sends them: in the format its {@code dateFormat} field holds and the language its {@code locale}
 * field holds, English where it holds none, as an API that takes a date's format in the body does.
 */
public final class BodyDates {

    private static final String FORMAT = "dateFormat";

    private BodyDates() {
    }

    /**
     * @param value a value the body holds
     * @param body the body, which holds the format and the language
     * @return the date the value is, if it is text in the body's format
     */
    public static Optional<LocalDate> read(final Object value, final Map<?, ?> body) {
        if (!(value instanceof String) || !(body.get(FORMAT) instanceof String)) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.parse((String) value, formatOf(body)));
        } catch (DateTimeParseException | IllegalArgumentException notADate) {
            return Optional.empty();
        }
    }

    /**
     * @param date a date the body is to hold
     * @param body the body it goes in
     * @return the date as text in the body's format, or in ISO form where the body holds no format
     */
    public static String written(final LocalDate date, final Object body) {
        if (!(body instanceof Map) || !(((Map<?, ?>) body).get(FORMAT) instanceof String)) {
            return date.toString();
        }
        return date.format(formatOf((Map<?, ?>) body));
    }

    private static DateTimeFormatter formatOf(final Map<?, ?> body) {
        final Object locale = body.get("locale");
        return DateTimeFormatter.ofPattern(String.valueOf(body.get(FORMAT)),
                locale instanceof String ? Locale.forLanguageTag(((String) locale).replace('_', '-')) : Locale.ENGLISH);
    }
}
