package io.github.fiftieshousewife.airgap.dialects.functions;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Oracle's functions H2's Oracle mode lacks, made functions of each new stand-in database by Oracle's pack. Their
 * classes name only java.base types: the dialects module is on the bootstrap class path, from which H2 makes functions
 * only of classes naming no java.sql type.
 */
public final class OracleFunctions {

    private static final double DAYS_IN_A_MONTH = 31;
    private static final double SECONDS_IN_A_DAY = 86_400;

    private OracleFunctions() {
    }

    /**
     * Oracle's TO_NUMBER of text written as a plain number.
     *
     * @param text the number as text, blanks around it allowed
     * @return the number, or null for null
     */
    public static BigDecimal toNumber(final String text) {
        return text == null ? null : new BigDecimal(text.trim());
    }

    /**
     * Oracle's MONTHS_BETWEEN: whole months when the two days of the month are the same, or both the last of their
     * months; otherwise the whole months and the rest as a fraction of a 31-day month, time of day included.
     *
     * @param later the later date
     * @param earlier the earlier date
     * @return the months between them, negative if the first is earlier; null if either is null
     */
    public static Double monthsBetween(final LocalDateTime later, final LocalDateTime earlier) {
        if (later == null || earlier == null) {
            return null;
        }
        final double months = (later.getYear() - earlier.getYear()) * 12 + later.getMonthValue()
                - earlier.getMonthValue();
        if (isSameDay(later, earlier)) {
            return months;
        }
        final LocalDateTime sameMonth = earlier.plusMonths((long) months);
        return months + ChronoUnit.SECONDS.between(sameMonth, later) / SECONDS_IN_A_DAY / DAYS_IN_A_MONTH;
    }

    // The same day of the month, or the last of each
    private static boolean isSameDay(final LocalDateTime later, final LocalDateTime earlier) {
        return later.getDayOfMonth() == earlier.getDayOfMonth() || isLastDay(later) && isLastDay(earlier);
    }

    private static boolean isLastDay(final LocalDateTime date) {
        return date.getDayOfMonth() == date.toLocalDate().lengthOfMonth();
    }
}
