package io.github.fiftieshousewife.airgap.dialects.functions;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * Oracle's ROUND of a date, made a function of each new stand-in database by Oracle's pack, which the rewrites send
 * here because H2's ROUND takes no date. Like OracleFunctions, it names only java.base types.
 */
public final class OracleDates {

    private static final Map<Pattern, UnaryOperator<LocalDateTime>> UNITS = byFormat();

    private OracleDates() {
    }

    // Each unit a format names, and how a date rounds to it: a year from the first of July, a month from its 16th day,
    // a day from noon, an hour from its 30th minute and a minute from its 30th second, as Oracle rounds
    private static Map<Pattern, UnaryOperator<LocalDateTime>> byFormat() {
        final Map<Pattern, UnaryOperator<LocalDateTime>> units = new LinkedHashMap<>();
        units.put(Pattern.compile("S?YYYY|S?YEAR|YYY|YY|Y"), date -> date.truncatedTo(ChronoUnit.DAYS)
                .withDayOfYear(1).plusYears(upFrom(date.getMonthValue(), 7)));
        units.put(Pattern.compile("MONTH|MON|MM|RM"), date -> date.truncatedTo(ChronoUnit.DAYS).withDayOfMonth(1)
                .plusMonths(upFrom(date.getDayOfMonth(), 16)));
        units.put(Pattern.compile("DDD|DD|J"), date -> date.truncatedTo(ChronoUnit.DAYS)
                .plusDays(upFrom(date.getHour(), 12)));
        units.put(Pattern.compile("HH|HH12|HH24"), date -> date.truncatedTo(ChronoUnit.HOURS)
                .plusHours(upFrom(date.getMinute(), 30)));
        units.put(Pattern.compile("MI"), date -> date.truncatedTo(ChronoUnit.MINUTES)
                .plusMinutes(upFrom(date.getSecond(), 30)));
        return units;
    }

    // One more of the unit when the part below it has reached the half
    private static long upFrom(final int part, final int half) {
        return part >= half ? 1 : 0;
    }

    /**
     * Oracle's ROUND of a date to the unit its format names.
     *
     * @param format the unit, as Oracle's format names it: a year, a month, a day, an hour or a minute
     * @return the date rounded, or null for null
     */
    public static LocalDateTime roundDate(final LocalDateTime date, final String format) {
        if (date == null || format == null) {
            return null;
        }
        final String unit = format.trim().toUpperCase(Locale.ROOT);
        return UNITS.entrySet().stream().filter(each -> each.getKey().matcher(unit).matches()).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("not a format ROUND of a date takes here: "
                        + format)).getValue().apply(date);
    }
}
