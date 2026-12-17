package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

// Whether a body sent meets a rule, where that can be told from the value: a field sent for required (and any body
// for a required rule holding false); a value in a closed set; a number within a bound, or text within a length; a
// number for a number type; the other field's value for one that must equal it; a date that parses as the other
// fields say. Empty where it can't be told, as for a
// pattern or a field not sent
final class Meets {

    private static final String SAME_AS = "sameAs";
    private static final List<String> BETWEEN_FIELDS = Arrays.asList(SAME_AS, DocumentedDates.KEYWORD);
    private static final List<String> LOWER = Arrays.asList("minimum", "minLength", "exclusiveMinimum");
    private static final List<String> UPPER = Arrays.asList("maximum", "maxLength", "exclusiveMaximum");
    private static final List<String> NUMBERS = Arrays.asList("integer", "number");
    private static final Pattern NUMBER = Pattern.compile("-?\\d{1,18}(\\.\\d{1,18})?");

    private Meets() {
    }

    static Optional<Boolean> of(final Rule rule, final Map<String, String> body) {
        final String value = body.get(rule.getPath());
        if ("required".equals(rule.getKeyword())) {
            return Optional.of(rule.getValues().contains("false") || value != null);
        }
        return value == null || rule.getValues().isEmpty() ? Optional.empty() : valued(rule, value, body);
    }

    private static Optional<Boolean> valued(final Rule rule, final String value, final Map<String, String> body) {
        if (BETWEEN_FIELDS.contains(rule.getKeyword())) {
            return betweenFields(rule, value, body);
        }
        if ("enum".equals(rule.getKeyword())) {
            return Optional.of(rule.getValues().contains(value));
        }
        return LOWER.contains(rule.getKeyword()) || UPPER.contains(rule.getKeyword()) ? within(rule, value)
                : typed(rule, value);
    }

    // Equal to the other field's value; or a date that parses with the pattern and locale the other fields hold
    private static Optional<Boolean> betweenFields(final Rule rule, final String value,
            final Map<String, String> body) {
        return SAME_AS.equals(rule.getKeyword()) ? Optional.ofNullable(body.get(rule.getValues().get(0)))
                .map(value::equals) : DocumentedDates.parses(rule, value, body);
    }

    private static Optional<Boolean> within(final Rule rule, final String value) {
        final Optional<BigDecimal> measured = rule.getKeyword().endsWith("Length")
                ? Optional.of(new BigDecimal(value.length())) : numberOf(value);
        return measured.flatMap(measure -> numberOf(rule.getValues().get(0))
                .map(bound -> isWithin(rule.getKeyword(), measure.compareTo(bound))));
    }

    // Whether a value compared with a bound, below it, equal or above, is within it: equal is within all but an
    // exclusive bound
    private static boolean isWithin(final String keyword, final int compared) {
        final int beyond = LOWER.contains(keyword) ? -compared : compared;
        return keyword.startsWith("exclusive") ? beyond < 0 : beyond <= 0;
    }

    private static Optional<Boolean> typed(final Rule rule, final String value) {
        final String type = "type".equals(rule.getKeyword()) ? rule.getValues().get(0) : "";
        if (NUMBERS.contains(type)) {
            return Optional.of(NUMBER.matcher(value).matches());
        }
        return "string".equals(type) ? Optional.of(true) : Optional.empty();
    }

    private static Optional<BigDecimal> numberOf(final String text) {
        return NUMBER.matcher(text).matches() ? Optional.of(new BigDecimal(text)) : Optional.empty();
    }
}
