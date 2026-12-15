package io.github.fiftieshousewife.airgap.localstart.explore.dates;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dates near today, kept relative to it: a page often chooses a date by today (a form's first visit date being
 * tomorrow, say), and an application often checks one against it (a visit must be after today), so a behaviour
 * replayed on another day must send the date as far from that day as it was from the day it was found. A value
 * written yyyy-MM-dd within WINDOW days of today is kept as {today}, {today+N} or {today-N}; read back, each is the
 * date that far from the day it is read. Any other value is kept as it is.
 */
public final class RelativeDates {

    private static final int WINDOW = 31;
    private static final Pattern DATE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
    private static final Pattern KEPT = Pattern.compile("\\{today(?:([+-]\\d+))?}");

    private final LocalDate today;

    /** @param clock today's, from the clock */
    public RelativeDates(final Clock clock) {
        this.today = LocalDate.now(clock);
    }

    /**
     * @param values values by their names
     * @return them, each date near today written relative to it
     */
    public Map<String, String> written(final Map<String, String> values) {
        final Map<String, String> written = new LinkedHashMap<>();
        values.forEach((name, value) -> written.put(name, relative(value)));
        return written;
    }

    /**
     * @param values values by their names, as written
     * @return them, each written relative to today read as a date again
     */
    public Map<String, String> read(final Map<String, String> values) {
        final Map<String, String> read = new LinkedHashMap<>();
        values.forEach((name, value) -> read.put(name, absolute(value)));
        return read;
    }

    private String relative(final String value) {
        final long days = daysFromToday(value);
        if (Math.abs(days) > WINDOW) {
            return value;
        }
        return days == 0 ? "{today}" : "{today" + (days > 0 ? "+" : "") + days + "}";
    }

    // How many days from today the date is, or Long.MAX_VALUE if it is no date
    private long daysFromToday(final String date) {
        if (date == null || !DATE.matcher(date).matches()) {
            return Long.MAX_VALUE;
        }
        try {
            return ChronoUnit.DAYS.between(today, LocalDate.parse(date));
        } catch (DateTimeParseException notADate) {
            return Long.MAX_VALUE;
        }
    }

    private String absolute(final String value) {
        final Matcher relative = value == null ? null : KEPT.matcher(value);
        if (relative == null || !relative.matches()) {
            return value;
        }
        return today.plusDays(relative.group(1) == null ? 0 : Long.parseLong(relative.group(1))).toString();
    }
}
