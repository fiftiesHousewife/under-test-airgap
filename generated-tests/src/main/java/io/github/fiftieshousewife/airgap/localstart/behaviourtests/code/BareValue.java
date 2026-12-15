package io.github.fiftieshousewife.airgap.localstart.behaviourtests.code;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

// A JSON value written unquoted, held as its text as sent: a number, true, false, null, or a token
final class BareValue {

    private static final List<String> WORDS = Arrays.asList("true", "false", "null");

    private final String text;

    BareValue(final String sent) {
        this.text = sent;
    }

    String sent() {
        return text;
    }

    // Whether a run of letters, digits and signs is a JSON number, true, false or null
    static boolean isOne(final String value) {
        return WORDS.contains(value) || !value.startsWith("+") && !value.startsWith(".") && isNumber(value);
    }

    private static boolean isNumber(final String value) {
        try {
            return new BigDecimal(value).scale() > Integer.MIN_VALUE;
        } catch (final NumberFormatException notANumber) {
            return false;
        }
    }
}
