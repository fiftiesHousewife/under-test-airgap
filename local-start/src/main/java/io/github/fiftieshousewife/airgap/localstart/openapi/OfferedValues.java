package io.github.fiftieshousewife.airgap.localstart.openapi;

import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The values a 400 offers a field it names, in an error entry that says which values the field takes: each value the
 * entry holds that is neither the field's name nor the value sent, as an application that lists a query parameter's
 * supported values among its error's arguments gives them; each listed as {@code "must be one of [ 1, 2 ]"}; and the
 * least whole number a bound allows, 1 for {@code "must be greater than 0"}. An API document often gives no values for
 * a field that takes only a few, and a made-up one never gets past it.
 */
public final class OfferedValues {

    private static final Pattern OFFERING = Pattern.compile("unsupported value|one of|(?:allowed|supported|possible"
            + "|valid|expected) values?|greater than|at least|minimum", Pattern.CASE_INSENSITIVE);
    private static final Pattern LISTED = Pattern.compile("one of\\s*[\\[(:]\\s*([^\\])]{1,200})",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern ABOVE = Pattern.compile("greater than (-?\\d{1,18})\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern FROM = Pattern.compile("(?:at least|minimum(?: value)?(?: is| of)?) (-?\\d{1,18})\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern A_VALUE = Pattern.compile("[\\w.:-]{1,40}");
    private static final Pattern QUOTES = Pattern.compile("^[`'\"]|[`'\"]$");
    private static final List<String> NAMING_KEYS = Arrays.asList("parameterName", "parameter", "param", "field",
            "fieldName", "property", "propertyName");

    private OfferedValues() {
    }

    /**
     * @param response the response's body
     * @param sent the fields the request held, by name, with their values
     * @return the values offered each field sent, by its name; none for a field no entry offers values
     */
    public static Map<String, Set<String>> of(final String response, final Map<String, String> sent) {
        final Map<String, Set<String>> offered = new LinkedHashMap<>();
        entries(parsed(response), sent, offered);
        return offered;
    }

    private static void entries(final Object node, final Map<String, String> sent,
            final Map<String, Set<String>> offered) {
        if (node instanceof Map) {
            final Map<?, ?> entry = (Map<?, ?>) node;
            offer(entry, sent, offered);
            entries(entry.values(), sent, offered);
        } else if (node instanceof Collection) {
            ((Collection<?>) node).forEach(each -> entries(each, sent, offered));
        }
    }

    private static void offer(final Map<?, ?> entry, final Map<String, String> sent,
            final Map<String, Set<String>> offered) {
        final String name = nameIn(entry);
        if (sent.containsKey(name) && offers(entry)) {
            offeredIn(entry, name, sent.get(name)).forEach(value -> offered.computeIfAbsent(name,
                    each -> new LinkedHashSet<>()).add(value));
        }
    }

    // The values the entry holds, but the field's name and the value sent
    private static Set<String> offeredIn(final Map<?, ?> entry, final String name, final String sentValue) {
        final Set<String> values = new LinkedHashSet<>();
        entry.forEach((key, value) -> valuesIn(key, value, values));
        values.remove(name);
        values.remove(sentValue);
        return values;
    }

    private static String nameIn(final Map<?, ?> entry) {
        return NAMING_KEYS.stream().map(entry::get).filter(String.class::isInstance).map(String.class::cast)
                .findFirst().orElse("");
    }

    private static boolean offers(final Map<?, ?> entry) {
        return entry.values().stream().anyMatch(value -> value instanceof String
                && OFFERING.matcher((String) value).find());
    }

    // A message's listed values and bound; a value of the entry's own, at any depth, but a message, a code or a name
    private static void valuesIn(final Object key, final Object value, final Set<String> values) {
        final String named = String.valueOf(key).toLowerCase(Locale.ROOT);
        if (value instanceof String && (named.contains("message") || named.contains("code"))) {
            fromText((String) value, values);
        } else if (!NAMING_KEYS.contains(String.valueOf(key))) {
            each(value, values);
        }
    }

    private static void each(final Object value, final Set<String> values) {
        if (value instanceof Map) {
            ((Map<?, ?>) value).forEach((key, inner) -> valuesIn(key, inner, values));
        } else if (value instanceof Collection) {
            ((Collection<?>) value).forEach(inner -> each(inner, values));
        } else if (value != null && A_VALUE.matcher(String.valueOf(value)).matches()) {
            values.add(String.valueOf(value));
        }
    }

    private static void fromText(final String text, final Set<String> values) {
        final Matcher listed = LISTED.matcher(text);
        if (listed.find()) {
            Arrays.stream(listed.group(1).split("[,|]")).map(each -> QUOTES.matcher(each.trim()).replaceAll(""))
                    .filter(each -> A_VALUE.matcher(each).matches()).forEach(values::add);
        }
        final Matcher above = ABOVE.matcher(text);
        if (above.find()) {
            values.add(new BigInteger(above.group(1)).add(BigInteger.ONE).toString());
        }
        final Matcher from = FROM.matcher(text);
        if (from.find()) {
            values.add(from.group(1));
        }
    }

    private static Object parsed(final String response) {
        try {
            return JsonText.parse(response);
        } catch (IllegalArgumentException notJson) {
            return null;
        }
    }
}
