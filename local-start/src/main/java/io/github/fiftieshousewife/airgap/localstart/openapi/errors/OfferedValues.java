package io.github.fiftieshousewife.airgap.localstart.openapi.errors;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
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

    private static final Pattern LISTED_APART = Pattern.compile("[,|]");
    private static final Pattern OFFERING = Pattern.compile("unsupported value|one of|(?:allowed|supported|possible"
            + "|valid|expected) values?|greater than|less than|at least|at most|minimum|maximum|between"
            + "|must be '", Pattern.CASE_INSENSITIVE);
    private static final Pattern LISTED = Pattern.compile("one of\\s*[\\[(:]\\s*([^\\])]{1,200})",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern QUOTED = Pattern.compile("'([^']{1,40})'");
    private static final Pattern QUOTED_LIST = Pattern.compile(
            "must be ('[^']{1,40}'(?:\\s*(?:,|or)\\s*'[^']{1,40}')+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern A_VALUE = Pattern.compile("[\\w.:-]{1,40}");
    private static final Pattern QUOTES = Pattern.compile("^[`'\"]|[`'\"]$");
    private static final Pattern QUOTED_DATE_PATTERN = Pattern.compile("[`'\"]([yMdE][yMdE ./,-]{4,30})[`'\"]");
    private static final Map<Pattern, BigInteger> BOUNDS = new LinkedHashMap<>();

    static {
        BOUNDS.put(bound("(?<!not |no )greater than (?!or equal)(-?\\d{1,18})\\b"), BigInteger.ONE);
        BOUNDS.put(bound("(?:at least|minimum(?: value)?(?: is| of)?|greater than or equal to|(?:not|no) less than)"
                + " (-?\\d{1,18})\\b"), BigInteger.ZERO);
        BOUNDS.put(bound("(?<!not |no )less than (?!or equal)(-?\\d{1,18})\\b"), BigInteger.ONE.negate());
        BOUNDS.put(bound("(?:at most|maximum(?: value)?(?: is| of)?|less than or equal to|(?:not|no) greater than"
                + "|no more than) (-?\\d{1,18})\\b"), BigInteger.ZERO);
        BOUNDS.put(bound("between (-?\\d{1,18}) and (-?\\d{1,18})\\b"), BigInteger.ZERO);
    }

    private OfferedValues() {
    }

    private static Pattern bound(final String pattern) {
        return Pattern.compile(pattern, Pattern.CASE_INSENSITIVE);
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
    private static void arguments(final Object value, final Set<String> values) {
        if (value instanceof Collection) {
            ((Collection<?>) value).forEach(each -> arguments(each, values));
        } else if (value instanceof Map) {
            arguments(((Map<?, ?>) value).get("value"), values);
        } else if (value != null && A_VALUE.matcher(shown(value)).matches()) {
            values.add(shown(value));
        }
    }

    // A number as the JSON held it, a whole one with no decimal point: the reader gives every number as a double
    private static String shown(final Object value) {
        return value instanceof Double ? BigDecimal.valueOf((Double) value).stripTrailingZeros().toPlainString()
                : String.valueOf(value);
    }

    private static void fromText(final String text, final Set<String> values) {
        final Matcher listed = LISTED.matcher(text);
        if (listed.find()) {
            Arrays.stream(LISTED_APART.split(listed.group(1))).map(each -> QUOTES.matcher(each.trim()).replaceAll(""))
                    .filter(each -> A_VALUE.matcher(each).matches()).forEach(values::add);
        }
        final Matcher quotedList = QUOTED_LIST.matcher(text);
        if (quotedList.find()) {
            final Matcher quoted = QUOTED.matcher(quotedList.group(1));
            while (quoted.find()) {
                values.add(quoted.group(1));
            }
        }
        BOUNDS.forEach((pattern, step) -> addBounds(pattern.matcher(text), step, values));
    }

    private static void addBounds(final Matcher bound, final BigInteger step, final Set<String> values) {
        if (bound.find()) {
            for (int group = 1; group <= bound.groupCount(); group++) {
                values.add(new BigInteger(bound.group(group)).add(step).toString());
            }
        }
    }
}
