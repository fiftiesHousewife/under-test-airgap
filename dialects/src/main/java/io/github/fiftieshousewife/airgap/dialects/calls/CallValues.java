package io.github.fiftieshousewife.airgap.dialects.calls;

import java.math.BigDecimal;

/**
 * A call's argument as a stub's value is written, so the two compare: a number without a decimal point if it has no
 * fraction, a boolean as true or false, anything else as its text; a null as null. Two values are the same when both
 * are null, both are numbers of equal value, or their texts are equal.
 */
public final class CallValues {

    private CallValues() {
    }

    /**
     * @param argument what the application gave a parameter
     * @return it as a stub's value is written; null for a null
     */
    public static String text(final Object argument) {
        if (argument instanceof Number) {
            return new BigDecimal(argument.toString()).stripTrailingZeros().toPlainString();
        }
        return argument == null ? null : argument.toString();
    }

    static boolean same(final String stubbed, final String given) {
        if (stubbed == null || given == null) {
            return stubbed == null && given == null;
        }
        return stubbed.equals(given) || sameNumber(stubbed, given);
    }

    private static boolean sameNumber(final String stubbed, final String given) {
        return isNumber(stubbed) && isNumber(given) && new BigDecimal(stubbed).compareTo(new BigDecimal(given)) == 0;
    }

    private static boolean isNumber(final String text) {
        try {
            return new BigDecimal(text).signum() >= -1;
        } catch (NumberFormatException notOne) {
            return false;
        }
    }
}
