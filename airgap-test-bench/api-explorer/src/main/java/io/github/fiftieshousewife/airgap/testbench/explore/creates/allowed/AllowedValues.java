package io.github.fiftieshousewife.airgap.testbench.explore.creates.allowed;

import io.github.fiftieshousewife.airgap.testbench.explore.endpointsql.UniqueValueMarkers;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The values one field of a create's body may be sent, from the API document: the constants its enum lists, and the
 * minimum, maximum, lengths and pattern its schema holds. Each value a try sends is fitted to them first: a value
 * that isn't one of the constants becomes the next constant not yet sent, a number out of range the nearest bound,
 * text too long or too short cut or repeated to fit, and text outside a pattern made to match it. A value no rule can
 * fit is sent as it is, as the explorer has none better.
 */
public final class AllowedValues {

    private static final Pattern NUMBER = Pattern.compile("-?\\d{1,18}(\\.\\d{1,18})?");
    private static final Pattern DIGITS = Pattern.compile("\\d+");
    private static final List<String> BOUNDS = Arrays.asList("minimum", "maximum", "exclusiveMinimum",
            "exclusiveMaximum");
    private static final List<String> NUMBERS = Arrays.asList("integer", "number");
    private final String type;
    private final List<String> constants;
    private final Map<String, String> limits;
    private final Set<String> alreadySent = new LinkedHashSet<>();

    /**
     * @param type the field's JSON type, such as integer
     * @param constants the values its enum lists; none if it lists none
     * @param limits its schema's limits, each by its key: minimum, maximum, minLength, maxLength and pattern
     */
    public AllowedValues(final String type, final List<String> constants, final Map<String, String> limits) {
        this.type = type;
        this.constants = new ArrayList<>(constants);
        this.limits = new HashMap<>(limits);
    }

    /** @return the values of a field the document lists no constant or limit for */
    public static AllowedValues any(final String type) {
        return new AllowedValues(type, Collections.emptyList(), Collections.emptyMap());
    }

    public String getType() {
        return type;
    }

    /**
     * @param value a value a try would send the field
     * @return the value fitted to the field's constants and limits, or empty if every constant was sent already
     */
    public Optional<String> fitted(final String value) {
        if (!constants.isEmpty()) {
            final Optional<String> constant = constants.contains(value) ? Optional.of(value)
                    : constants.stream().filter(each -> !alreadySent.contains(each)).findFirst();
            constant.ifPresent(alreadySent::add);
            return constant;
        }
        return Optional.of(NUMBERS.contains(type) && NUMBER.matcher(value).matches() ? inRange(value)
                : patterned(ofLength(value)));
    }

    /** @param value a value the field was sent, so a value it may not be sent isn't fitted to it again */
    public void sent(final String value) {
        alreadySent.add(value);
    }

    /**
     * @param value a value the field may be sent
     * @return whether it meets the field's pattern, if it has one
     */
    public boolean matches(final String value) {
        return !limits.containsKey("pattern") || Pattern.compile(limits.get("pattern")).matcher(value).find();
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
        return Optional.ofNullable(limits.get(key)).filter(text -> NUMBER.matcher(text).matches())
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
        final boolean bounded = TakenByType.isNumber(value) && limits.keySet().stream().anyMatch(BOUNDS::contains);
        final String typed = type != null && !bounded ? type : TakenByType.isNumber(value) ? "number" : "string";
        return new AllowedValues(typed, Collections.emptyList(), limits).fitted(value).orElse(value);
    }
}
