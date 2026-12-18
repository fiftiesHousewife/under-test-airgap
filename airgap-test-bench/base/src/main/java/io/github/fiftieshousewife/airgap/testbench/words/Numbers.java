package io.github.fiftieshousewife.airgap.testbench.words;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * A number written as text, as the explorer reads one in a value, a limit or a comparison: a minus if it is below zero,
 * up to 18 digits, and up to 18 more after a point. A sign of plus, an exponent and digit groups are text.
 */
public final class Numbers {

    private static final Pattern NUMBER = Pattern.compile("-?\\d{1,18}(\\.\\d{1,18})?");

    private Numbers() {
    }

    /** @param text a value, or null @return whether it is a number */
    public static boolean isNumber(final String text) {
        return text != null && NUMBER.matcher(text).matches();
    }

    /** @param text a value, or null @return the number it is; none if it is no number */
    public static Optional<BigDecimal> of(final String text) {
        return isNumber(text) ? Optional.of(new BigDecimal(text)) : Optional.empty();
    }
}
