package io.github.fiftieshousewife.airgap.dialectcontracts;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Locale;
import java.util.regex.Pattern;

// A column's value, or a column's default, written the same way whichever database gave it: a number by its value
// (1, 1.0 and 1.00 alike), a boolean as true or false, a timestamp as a local date and time, bytes in hex, the rest
// as the database's text for it. A default loses Postgres's casts (::character varying) and its spelling of the time
// now, and a default of null is none.
@SuppressFBWarnings(value = {"IMPROPER_UNICODE", "REDOS"},
        justification = "Defaults from a database catalog, written alike to compare, in a test")
final class Values {

    private static final Pattern CAST = Pattern.compile("::[a-z ]+(?:\\(\\d+(?:,\\d+)?\\))?(?:\\[\\])?");
    private static final Pattern WRAPPED = Pattern.compile("^\\((.*)\\)$");

    private Values() {
    }

    static String of(final ResultSet rows, final int column) throws SQLException {
        final Object value = rows.getObject(column);
        if (value == null || value instanceof Boolean) {
            return String.valueOf(value);
        }
        final String plain = plain(value);
        if (plain != null) {
            return plain;
        }
        return value instanceof byte[] ? bytes(rows, column, (byte[]) value) : rows.getString(column);
    }

    // A number or a timestamp, written alike whichever database gave it; null for any other value
    private static String plain(final Object value) {
        if (value instanceof Number) {
            return new BigDecimal(value.toString()).stripTrailingZeros().toPlainString();
        }
        return value instanceof Timestamp ? ((Timestamp) value).toLocalDateTime().toString() : null;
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
        String normal = CAST.matcher(written.trim().toLowerCase(Locale.ROOT)).replaceAll("");
        normal = WRAPPED.matcher(normal).replaceAll("$1").replace("now()", "current_timestamp");
        return "null".equals(normal) ? "" : " default " + normal;
    }
}
