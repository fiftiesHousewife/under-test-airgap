package io.github.fiftieshousewife.airgap.dialects.functions;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Oracle's functions H2's Oracle mode lacks, made functions of each new stand-in database by Oracle's pack. Their
 * classes name only java.base types: the dialects module is on the bootstrap class path, from which H2 makes functions
 * only of classes naming no java.sql type.
 */
public final class OracleFunctions {

    private static final double DAYS_IN_A_MONTH = 31;
    private static final double SECONDS_IN_A_DAY = 86_400;
    private static final Map<String, Pattern> SIGNS = negativeSigns();
    private static final Pattern GROUPING = Pattern.compile("[,\\s$]");

    private OracleFunctions() {
    }

    private static Map<String, Pattern> negativeSigns() {
        final Map<String, Pattern> signs = new HashMap<>();
        signs.put("MI", Pattern.compile("(.*)-"));
        signs.put("PR", Pattern.compile("<(.*)>"));
        return signs;
    }

    /**
     * Oracle's TO_NUMBER of text written as a plain number.
     *
     * @param text the number as text, blanks around it allowed
     * @return the number, or null for null
     */
    public static BigDecimal toNumber(final String text) {
        return text == null ? null : number(new BigDecimal(text.trim()));
    }

    /**
     * Oracle's TO_NUMBER of text written as its format model says, with the decimal point a full stop and the group
     * separator a comma, as an AMERICA territory writes them: group separators, blanks and a currency sign are left
     * out, a minus sign may lead, or trail where the model ends in MI, and angle brackets mean negative where it ends
     * in PR.
     *
     * @param text the number as text
     * @param format the format model, such as 9,999.99, $999.99MI or 999PR
     * @return the number, or null if either is null
     */
    public static BigDecimal toNumber(final String text, final String format) {
        if (text == null || format == null) {
            return null;
        }
        return signed(GROUPING.matcher(text).replaceAll(""), format.trim().toUpperCase(Locale.ROOT));
    }

    // Negative if the model ends in MI and the text in a minus sign, or the model in PR and the text in angle brackets
    private static BigDecimal signed(final String digits, final String model) {
        final Pattern sign = SIGNS.get(model.substring(Math.max(0, model.length() - 2)));
        final Matcher negative = sign == null ? null : sign.matcher(digits);
        return number(negative != null && negative.matches() ? new BigDecimal(negative.group(1)).negate()
                : new BigDecimal(digits));
    }

    /**
     * Oracle's MONTHS_BETWEEN: whole months when the two days of the month are the same, or both the last of their
     * months; otherwise the whole months and the rest as a fraction of a 31-day month, time of day included.
     *
     * @param later the date counted to; if earlier than the other, the result is negative
     * @param earlier the date counted from
     * @return the months between them, negative if the first is earlier; null if either is null
     */
    public static BigDecimal monthsBetween(final LocalDateTime later, final LocalDateTime earlier) {
        if (later == null || earlier == null) {
            return null;
        }
        final double months = (later.getYear() - earlier.getYear()) * 12 + later.getMonthValue()
                - earlier.getMonthValue();
        if (isSameDay(later, earlier)) {
            return number(BigDecimal.valueOf(months));
        }
        final LocalDateTime sameMonth = earlier.plusMonths((long) months);
        return number(BigDecimal.valueOf(
                months + ChronoUnit.SECONDS.between(sameMonth, later) / SECONDS_IN_A_DAY / DAYS_IN_A_MONTH));
    }

    // As Oracle's NUMBER holds a value: no trailing zeros after the point, so 13.50 is 13.5 and 1.0 is 1
    private static BigDecimal number(final BigDecimal value) {
        final BigDecimal stripped = value.stripTrailingZeros();
        return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
    }

    /**
     * Oracle's SYS_CONTEXT, which tools ask about the session at start: Hibernate asks USERENV's CLOUD_SERVICE, to tell
     * Oracle's own cloud, and Flyway its CURRENT_SCHEMA, to make its history table there. The function takes no
     * connection: it is loaded with the agent, by a class loader that can't see {@code java.sql}.
     *
     * @param namespace the namespace, such as USERENV
     * @param parameter the parameter asked about
     * @return USERENV's LANGUAGE, as a database made by default has it, and its CURRENT_SCHEMA, PUBLIC, the schema
     *     each stand-in connection starts in, where the rules can't send the call to H2's CURRENT_SCHEMA, as when the
     *     names are bound parameters; null for any other, as an on-premises database has it
     */
    @SuppressFBWarnings(value = "IMPROPER_UNICODE",
            justification = "Oracle's namespaces and parameters are ASCII names, upper-cased in the root locale")
    public static String sysContext(final String namespace, final String parameter) {
        switch ((namespace + "." + parameter).toUpperCase(Locale.ROOT)) {
            case "USERENV.LANGUAGE":
                return "AMERICAN_AMERICA.AL32UTF8";
            case "USERENV.CURRENT_SCHEMA":
                return "PUBLIC";
            default:
                return null;
        }
    }

    // The same day of the month, or the last of each
    private static boolean isSameDay(final LocalDateTime later, final LocalDateTime earlier) {
        return later.getDayOfMonth() == earlier.getDayOfMonth() || isLastDay(later) && isLastDay(earlier);
    }

    private static boolean isLastDay(final LocalDateTime date) {
        return date.getDayOfMonth() == date.toLocalDate().lengthOfMonth();
    }
}
