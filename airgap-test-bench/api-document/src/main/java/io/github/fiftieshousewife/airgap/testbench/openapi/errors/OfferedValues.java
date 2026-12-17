package io.github.fiftieshousewife.airgap.testbench.openapi.errors;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The values a 400 offers a field it names, in an error that says which values the field takes (see {@link
 * ErrorEntries}'s formats): each listed as {@code "must be one of [ 1, 2 ]"} or {@code "must be 'green', 'red' or
 * 'blue'"}; the bound a message gives, the least whole number above it for {@code "must be greater than 0"} and the
 * greatest below it for {@code "must be less than 10"}, and the bound itself for {@code "must be not greater than
 * 100"}; both ends of a range, 1 and 5 for {@code "must be between 1 and 5"}; and each value among the error's
 * arguments, as Spring's errors and some applications' give the bound or the values a field takes. The field's name and
 * the value sent aren't offered. An API document often gives no values for a field that takes only a few, and a made-up
 * one never gets past it.
 */
public final class OfferedValues {

    private static final Pattern OFFERING = Pattern.compile("unsupported value|one of|(?:allowed|supported|possible"
            + "|valid|expected) values?|greater than|less than|at least|at most|minimum|maximum|between"
            + "|must be '", Pattern.CASE_INSENSITIVE);
    private static final Pattern QUOTED_DATE_PATTERN = Pattern.compile("[`'\"]([yMdE][yMdE ./,-]{4,30})[`'\"]");
    private static final Pattern WHOLE = Pattern.compile("-?\\d{1,18}");
    private static final Map<String, BigInteger> STEPS = new LinkedHashMap<>();

    static {
        STEPS.put("minimum", BigInteger.ZERO);
        STEPS.put("maximum", BigInteger.ZERO);
        STEPS.put("exclusiveMinimum", BigInteger.ONE);
        STEPS.put("exclusiveMaximum", BigInteger.ONE.negate());
    }

    private OfferedValues() {
    }

    /**
     * @param response the response's body
     * @param sent the fields the request held, by name, with their values
     * @return the values offered each field sent, by its name; none for a field no error offers values
     */
    public static Map<String, Set<String>> of(final String response, final Map<String, String> sent) {
        final Map<String, Set<String>> offered = new LinkedHashMap<>();
        ErrorEntries.of(response).stream().filter(entry -> entry.says(OFFERING)).forEach(entry -> entry
                .among(sent.keySet()).ifPresent(name -> {
                    final Set<String> values = offeredIn(entry);
                    values.remove(name);
                    values.remove(sent.get(name));
                    if (!values.isEmpty()) {
                        offered.computeIfAbsent(name, ignoredEach -> new LinkedHashSet<>()).addAll(values);
                    }
                }));
        return offered;
    }

    /**
     * The date pattern an error quotes for each field it names, as {@code "invalid based on the dateFormat: `dd MMMM
     * yyyy`"} or {@code "Failed to convert ... @DateTimeFormat(pattern='dd/MM/yyyy')"}.
     *
     * @param response the response's body
     * @param sent the fields the request held, by name, with their values
     * @return the pattern for each field named, by its name
     */
    public static Map<String, String> datePatterns(final String response, final Map<String, String> sent) {
        final Map<String, String> patterns = new LinkedHashMap<>();
        ErrorEntries.of(response).forEach(entry -> {
            final Matcher quoted = QUOTED_DATE_PATTERN.matcher(entry.getTexts());
            while (quoted.find()) {
                final String pattern = quoted.group(1);
                if (Stream.of("y", "M", "d").allMatch(pattern::contains)) {
                    entry.among(sent.keySet()).ifPresent(name -> patterns.putIfAbsent(name, pattern.trim()));
                }
            }
        });
        return patterns;
    }

    private static Set<String> offeredIn(final ErrorEntry entry) {
        final Set<String> values = new LinkedHashSet<>();
        fromText(entry.getTexts(), values);
        entry.getFields().forEach((key, value) -> {
            if (String.valueOf(key).startsWith("arg")) {
                arguments(value, values);
            }
        });
        return values;
    }

    // Each argument as it is, or under value, as {"value": 5}; a list of them, each
    static void arguments(final Object value, final Set<String> values) {
        if (value instanceof Collection) {
            ((Collection<?>) value).forEach(each -> arguments(each, values));
        } else if (value instanceof Map) {
            arguments(((Map<?, ?>) value).get("value"), values);
        } else if (value != null && ListedValues.A_VALUE.matcher(shown(value)).matches()) {
            values.add(shown(value));
        }
    }

    // A number as the JSON held it, a whole one with no decimal point: the reader gives every number as a double
    private static String shown(final Object value) {
        return value instanceof Double ? BigDecimal.valueOf((Double) value).stripTrailingZeros().toPlainString()
                : String.valueOf(value);
    }

    private static void fromText(final String text, final Set<String> values) {
        ListedValues.fromText(text, values);
        addBounds(text, values);
    }

    // Each whole-number bound the text says, the nearest number inside an exclusive one; a count of characters isn't
    // a value
    private static void addBounds(final String text, final Set<String> values) {
        SaidBounds.of(text).forEach((keyword, bound) -> Optional.ofNullable(STEPS.get(keyword))
                .filter(ignored -> WHOLE.matcher(bound).matches())
                .ifPresent(step -> values.add(new BigInteger(bound).add(step).toString())));
    }
}
