package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The value each field is given that fits the column the database said its value was too long for, as H2 says
 * "Value too long for column \"provision_percentage DECIMAL(5, 2)\": \"32780.00 (7)\"": the field sent that value
 * is given 1 for a number column, and its value cut to the column's length for a text one.
 */
public final class ColumnFits {

    private static final Pattern TOO_LONG = Pattern.compile(
            "Value too long for column \"\\w+ ([A-Z ]+)\\((\\d+)(?:, ?\\d+)?\\)\": \"'?(.*?)'? \\(\\d+\\)\"");
    private static final Pattern NUMBER_TYPE = Pattern.compile("DECIMAL|NUMERIC|INT|DOUBLE|REAL|FLOAT");

    private ColumnFits() {
    }

    /**
     * @param text the failure's text
     * @param sent the values the try sent, by field
     * @return the value that fits, by the field that was sent the value too long
     */
    public static Map<String, String> of(final String text, final Map<String, String> sent) {
        final Map<String, String> fits = new LinkedHashMap<>();
        final Matcher found = TOO_LONG.matcher(text.replace("\\\"", "\""));
        while (found.find()) {
            fits.putAll(fitting(found, sent));
        }
        return fits;
    }

    // The field sent the value the database quoted, with 1 for a number column, else its value cut to the length
    private static Map<String, String> fitting(final Matcher found, final Map<String, String> sent) {
        final boolean number = NUMBER_TYPE.matcher(found.group(1)).find();
        final String value = found.group(3);
        final int length = Integer.parseInt(found.group(2));
        final Map<String, String> fits = new LinkedHashMap<>();
        sent.entrySet().stream().filter(each -> number ? sameNumber(each.getValue(), value)
                : value.equals(each.getValue())).forEach(each -> fits.put(each.getKey(), number ? "1"
                        : each.getValue().substring(0, Math.min(length, each.getValue().length()))));
        return fits;
    }

    private static boolean sameNumber(final String sent, final String quoted) {
        return number(sent).flatMap(one -> number(quoted).map(other -> one.compareTo(other) == 0)).orElse(false);
    }

    private static Optional<BigDecimal> number(final String text) {
        try {
            return Optional.of(new BigDecimal(text));
        } catch (NumberFormatException notANumber) {
            return Optional.empty();
        }
    }
}
