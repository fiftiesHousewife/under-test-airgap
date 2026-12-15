package io.github.fiftieshousewife.airgap.testbench.explore.creates.text;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The value each field is given from an error that names no field and whose arguments hold two values, one of them a
 * value only that field was sent: the other, as the value the rule expected. A chart's first range that starts at
 * 1000 fails with arguments [0, 1000], and only the range's start was sent 1000, so it is sent 0.
 */
public final class ExpectedValues {

    private ExpectedValues() {
    }

    /**
     * @param text the failure's text
     * @param sent the values the try sent, by field
     * @return the value expected, by the one field sent the other value
     */
    public static Map<String, String> of(final String text, final Map<String, String> sent) {
        final Map<String, String> expected = new LinkedHashMap<>();
        errors(text).stream().filter(error -> isBlank(error.get("parameterName"))).map(ExpectedValues::argumentValues)
                .filter(values -> values.size() == 2).forEach(values -> {
                    for (int at = 0; at < 2; at++) {
                        final List<String> holding = holding(sent, values.get(at));
                        if (holding.size() == 1) {
                            expected.putIfAbsent(holding.get(0), values.get(1 - at));
                        }
                    }
                });
        return expected;
    }

    private static List<Map<?, ?>> errors(final String text) {
        try {
            final Object parsed = JsonText.parse(text);
            final Object errors = parsed instanceof Map ? ((Map<?, ?>) parsed).get("errors") : null;
            return errors instanceof List ? ((List<?>) errors).stream().filter(Map.class::isInstance)
                    .map(each -> (Map<?, ?>) each).collect(Collectors.toList()) : Collections.emptyList();
        } catch (IllegalArgumentException notJson) {
            return Collections.emptyList();
        }
    }

    // Each value an argument holds, a list's items one by one, as text
    private static List<String> argumentValues(final Map<?, ?> error) {
        final List<String> values = new ArrayList<>();
        final Object args = error.get("args");
        if (args instanceof List) {
            ((List<?>) args).stream().filter(Map.class::isInstance).map(arg -> ((Map<?, ?>) arg).get("value"))
                    .forEach(value -> addTo(values, value));
        }
        return values;
    }

    private static void addTo(final List<String> values, final Object value) {
        if (value instanceof List) {
            ((List<?>) value).forEach(item -> values.add(textOf(item)));
        } else if (value != null) {
            values.add(textOf(value));
        }
    }

    // A number as it is written plainly, 0 and not 0.0
    private static String textOf(final Object value) {
        return value instanceof Number
                ? new BigDecimal(String.valueOf(value)).stripTrailingZeros().toPlainString() : String.valueOf(value);
    }

    private static List<String> holding(final Map<String, String> sent, final String value) {
        return sent.entrySet().stream().filter(each -> same(each.getValue(), value)).map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    private static boolean same(final String sent, final String value) {
        try {
            return new BigDecimal(sent).compareTo(new BigDecimal(value)) == 0;
        } catch (NumberFormatException notNumbers) {
            return value.equals(sent);
        }
    }

    private static boolean isBlank(final Object name) {
        return name == null || String.valueOf(name).trim().isEmpty();
    }
}
