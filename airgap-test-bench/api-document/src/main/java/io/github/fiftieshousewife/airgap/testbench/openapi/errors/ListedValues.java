package io.github.fiftieshousewife.airgap.testbench.openapi.errors;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The closed set a 400 lists for a field it names: the values of {@code "must be one of [ 1, 2 ]"}, of {@code "must be
 * 'green', 'red' or 'blue'"}, or a list among the arguments of an error that says it lists values, as "one of" or
 * "allowed values" do. A bound, a lone argument, or a list in another error, of ids not found, lists none: the field
 * takes other values too. The field's name and the value sent are left out.
 */
public final class ListedValues {

    static final Pattern A_VALUE = Pattern.compile("[\\w.:-]{1,40}");
    private static final Pattern LISTED_APART = Pattern.compile("[,|]");
    private static final Pattern LISTED = Pattern.compile("one of\\s*[\\[(:]\\s*([^\\])]{1,200})",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern QUOTED = Pattern.compile("'([^']{1,40})'");
    private static final Pattern QUOTED_LIST = Pattern.compile(
            "must be ('[^']{1,40}'(?:\\s*(?:,|or)\\s*'[^']{1,40}')+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern LISTING = Pattern.compile("unsupported value|one of|(?:allowed|supported|possible"
            + "|valid|expected) values?", Pattern.CASE_INSENSITIVE);
    private static final Pattern QUOTES = Pattern.compile("^[`'\"]|[`'\"]$");

    private ListedValues() {
    }

    /**
     * @param response the response's body
     * @param sent the fields the request held, by name, with their values
     * @return the values listed for each field sent, by its name; none for a field no error lists values for
     */
    public static Map<String, Set<String>> of(final String response, final Map<String, String> sent) {
        final Map<String, Set<String>> listed = new LinkedHashMap<>();
        ErrorEntries.of(response).forEach(entry -> entry.among(sent.keySet()).ifPresent(name -> {
            final Set<String> values = new LinkedHashSet<>();
            fromText(entry.getTexts(), values);
            if (entry.says(LISTING)) {
                entry.getFields().forEach((key, value) -> listedArguments(String.valueOf(key), value, values));
            }
            values.remove(name);
            values.remove(sent.get(name));
            if (!values.isEmpty()) {
                listed.computeIfAbsent(name, ignored -> new LinkedHashSet<>()).addAll(values);
            }
        }));
        return listed;
    }

    static void fromText(final String text, final Set<String> values) {
        final Matcher listed = LISTED.matcher(text);
        if (listed.find()) {
            Arrays.stream(LISTED_APART.split(listed.group(1)))
                    .map(each -> QUOTES.matcher(each.trim()).replaceAll(""))
                    .filter(each -> A_VALUE.matcher(each).matches())
                    .forEach(values::add);
        }
        final Matcher quotedList = QUOTED_LIST.matcher(text);
        if (quotedList.find()) {
            final Matcher quoted = QUOTED.matcher(quotedList.group(1));
            while (quoted.find()) {
                values.add(quoted.group(1));
            }
        }
    }

    // A list among the arguments, as {"value": [1, 2]}; a lone argument, as {"value": 5}, lists nothing
    private static void listedArguments(final String key, final Object value, final Set<String> values) {
        if (key.startsWith("arg")) {
            final Collection<?> items = value instanceof Collection ? (Collection<?>) value
                    : Collections.singletonList(value);
            items.stream()
                    .map(item -> item instanceof Map ? ((Map<?, ?>) item).get("value") : item)
                    .filter(Collection.class::isInstance)
                    .forEach(list -> OfferedValues.arguments(list, values));
        }
    }
}
