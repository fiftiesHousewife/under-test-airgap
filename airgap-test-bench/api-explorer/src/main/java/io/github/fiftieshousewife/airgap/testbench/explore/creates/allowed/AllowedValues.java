package io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed;

import io.github.fiftieshousewife.airgap.testbench.explore.endpointsql.UniqueValueMarkers;
import io.github.fiftieshousewife.airgap.testbench.words.Numbers;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

// A value fitted to one field's limits: the minimum, maximum, lengths and pattern its rules hold. A number out of
// range becomes the nearest bound, text too long or too short is cut or repeated to fit, and text outside a pattern is
// made to match it. A value no limit can fit is left as it is, as the explorer has none better
final class AllowedValues {

    private static final Pattern DIGITS = Pattern.compile("\\d+");
    private static final List<String> BOUNDS = Arrays.asList("minimum", "maximum", "exclusiveMinimum",
            "exclusiveMaximum");
    private static final List<String> NUMBERS = Arrays.asList("integer", "number");
    private final String type;
    private final Map<String, String> limits;

    private AllowedValues(final String type, final Map<String, String> limits) {
        this.type = type;
        this.limits = new HashMap<>(limits);
    }

    private String fitted(final String value) {
        return NUMBERS.contains(type) && Numbers.isNumber(value) ? inRange(value) : patterned(ofLength(value));
    }

    // A number below the lowest value allowed, that value; above the highest, the lowest too where there is one, else
    // the highest: a code's range often ends with its most demanding choice, such as accrual accounting
    private String inRange(final String value) {
        final BigDecimal number = new BigDecimal(value);
        final Optional<BigDecimal> lowest = bound("minimum", "exclusiveMinimum", BigDecimal.ONE);
        final Optional<BigDecimal> highest = bound("maximum", "exclusiveMaximum", BigDecimal.ONE.negate());
        if (lowest.filter(low -> number.compareTo(low) < 0).isPresent()
                || lowest.isPresent() && highest.filter(high -> number.compareTo(high) > 0).isPresent()) {
            return lowest.get().toPlainString();
        }
        return highest.filter(high -> number.compareTo(high) > 0).map(BigDecimal::toPlainString).orElse(value);
    }

    // The bound a schema gives, moved by the step where it is exclusive: by a flag beside the bound, as OpenAPI 3.0
    // writes it, or as a bound of its own, as 3.1 does
    private Optional<BigDecimal> bound(final String key, final String exclusive, final BigDecimal step) {
        final Optional<BigDecimal> own = numberAt(exclusive).map(bound -> bound.add(step));
        return own.isPresent() ? own : numberAt(key).map(bound -> "true".equals(limits.get(exclusive))
                ? bound.add(step) : bound);
    }

    private Optional<BigDecimal> numberAt(final String key) {
        return Optional.ofNullable(limits.get(key)).filter(Numbers::isNumber)
                .map(text -> new BigDecimal(text).stripTrailingZeros());
    }

    // Text longer than the maximum length cut to it, and text shorter than the minimum repeated until it fits
    private String ofLength(final String value) {
        final int shortest = lengthOf("minLength").orElse(0);
        final StringBuilder longer = new StringBuilder(value);
        while (!value.isEmpty() && longer.length() < shortest) {
            longer.append(value);
        }
        final String fitting = longer.substring(0, Math.max(value.length(), Math.min(longer.length(), shortest)));
        return lengthOf("maxLength").map(longest -> UniqueValueMarkers.cut(fitting, longest)).orElse(fitting);
    }

    // Text the field's pattern doesn't match made to match it, within the field's lengths (see PatternValues); as it
    // is where no text tried matches
    private String patterned(final String text) {
        final String pattern = limits.get("pattern");
        return pattern == null ? text : PatternValues.of(pattern, text, this::withinLengths).orElse(text);
    }

    private int withinLengths(final int length) {
        return Math.min(Math.max(length, lengthOf("minLength").orElse(0)),
                lengthOf("maxLength").orElse(Integer.MAX_VALUE));
    }

    // A length the schema gives, at most the largest a Java string holds, as a schema written from @Size(min = 3)
    // gives that as its maximum
    private Optional<Integer> lengthOf(final String key) {
        return Optional.ofNullable(limits.get(key)).filter(text -> DIGITS.matcher(text).matches())
                .map(text -> text.length() > 9 ? Integer.MAX_VALUE : Integer.parseInt(text));
    }

    // The value fitted to the limits as a value of the type; as a number or text by its form where none is declared,
    // or where a number meets bounds, which hold only numbers, whatever type the document declares
    static String fittedTo(final String type, final Map<String, String> limits, final String value) {
        final boolean bounded = Numbers.isNumber(value) && limits.keySet().stream().anyMatch(BOUNDS::contains);
        final String typed = type != null && !bounded ? type : Numbers.isNumber(value) ? "number" : "string";
        return new AllowedValues(typed, limits).fitted(value);
    }
}
