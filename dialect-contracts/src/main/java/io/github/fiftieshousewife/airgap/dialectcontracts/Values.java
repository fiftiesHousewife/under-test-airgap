package io.github.fiftieshousewife.airgap.dialectcontracts;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.regex.Pattern;

// A column's value, or a column's default, written the same way whichever database gave it: a number by its value
// (1, 1.0 and 1.00 alike), a boolean as true or false, a timestamp as a local date and time, bytes in hex, the rest
// as the database's text for it, on one line. A timestamp within a day of the snapshot, or a date from the day before
// it on, was set by the clock as the migrations ran, so it is written as that, not as the time or date, which would
// differ every run. A default loses each
// database's casts and parentheses, the time now is current_timestamp however spelled, a number is its value, and a
// default of null is none.
@SuppressFBWarnings(value = {"IMPROPER_UNICODE", "REDOS"},
        justification = "Defaults from a database catalog, written alike to compare, in a test")
final class Values {

    private static final Pattern CAST = Pattern.compile("::[a-z ]+(?:\\(\\d+(?:,\\d+)?\\))?(?:\\[\\])?");
    private static final Pattern WRAPPED = Pattern.compile("^\\((.*)\\)$");
    private static final Pattern CAST_AS = Pattern.compile("^cast\\((.+) as [a-z ]+(?:\\(\\d+(?:,\\d+)?\\))?\\)$");
    private static final Pattern NOW = Pattern.compile(
            "^(?:now\\(\\)|localtimestamp|current_timestamp(?:\\(\\d\\))?)$");
    private static final Pattern NUMERIC_TEXT = Pattern.compile("^-?\\d+(?:\\.\\d+)?$");
    private static final String MIGRATION_TIME = "(the migration's time)";
    private static final String MIGRATION_DATE = "(the migration's date)";

    private Values() {
    }

    static String of(final ResultSet rows, final int column, final LocalDateTime clockAfter) throws SQLException {
        final Object value = rows.getObject(column);
        if (value == null || value instanceof Boolean) {
            return String.valueOf(value);
        }
        final String plain = plain(value, clockAfter);
        if (plain != null) {
            return plain;
        }
        return value instanceof byte[] ? bytes(rows, column, (byte[]) value) : escaped(rows.getString(column));
    }

    // Text on one line, so each row is one line of a snapshot: a backslash, line break or tab written as in Java
    private static String escaped(final String text) {
        return text.replace("\\", "\\\\").replace("\r", "\\r").replace("\n", "\\n").replace("\t", "\\t");
    }

    // A number, a timestamp or a date, written alike whichever database gave it; null for any other value
    private static String plain(final Object value, final LocalDateTime clockAfter) {
        return value instanceof Number ? number(value.toString()) : moment(value, clockAfter);
    }

    // A timestamp after the time given, which only the clock as the migrations ran can have set, as that; a date as
    // date says; null for any other value
    private static String moment(final Object value, final LocalDateTime clockAfter) {
        if (value instanceof Timestamp) {
            final LocalDateTime time = ((Timestamp) value).toLocalDateTime();
            return time.isAfter(clockAfter) ? MIGRATION_TIME : time.toString();
        }
        return value instanceof Date || value instanceof LocalDate ? date(value, clockAfter) : null;
    }

    // A date from the day before the snapshot on, which only the clock as the migrations ran can have set (a seeded
    // current_date), as that; any other as the date
    private static String date(final Object value, final LocalDateTime clockAfter) {
        final LocalDate day = value instanceof Date ? ((Date) value).toLocalDate() : (LocalDate) value;
        return day.isBefore(clockAfter.toLocalDate()) ? day.toString() : MIGRATION_DATE;
    }

    private static String number(final String number) {
        return new BigDecimal(number).stripTrailingZeros().toPlainString();
    }

    // Bytes in hex, unless they are JSON, which H2 gives as bytes and Postgres as text
    private static String bytes(final ResultSet rows, final int column, final byte[] value) throws SQLException {
        return "json".equals(Types.of(rows.getMetaData().getColumnTypeName(column), 0, 0)) ? rows.getString(column)
                : hex(value);
    }

    private static String hex(final byte[] bytes) {
        final StringBuilder hex = new StringBuilder("0x");
        for (final byte each : bytes) {
            hex.append(String.format(Locale.ROOT, "%02x", each));
        }
        return hex.toString();
    }

    static String defaultOf(final String written) {
        if (written == null) {
            return "";
        }
        final String normal = normalised(written.trim().toLowerCase(Locale.ROOT));
        return "null".equals(normal) ? "" : " default " + normal;
    }

    // A default without casts, either database's (::numeric, CAST(0 AS DECFLOAT)) or wrapping parentheses; the time
    // now as current_timestamp, however spelled; a number by its value
    private static String normalised(final String lower) {
        String normal = WRAPPED.matcher(CAST.matcher(lower).replaceAll("")).replaceAll("$1");
        normal = CAST_AS.matcher(normal).replaceAll("$1");
        normal = NOW.matcher(normal).replaceAll("current_timestamp");
        return NUMERIC_TEXT.matcher(normal).matches() ? number(normal) : normal;
    }
}
