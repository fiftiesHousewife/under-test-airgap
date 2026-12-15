package io.github.fiftieshousewife.airgap.dialects.data;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The tables a statement writes to and names, as the stand-in keeps a table's data by them, each named as
 * {@code <database>/<table>}, the table's name without its schema or quotes, lowercased.
 */
public final class WrittenTables {

    private static final Pattern WRITTEN = Pattern.compile(
            "^\\s*(?:insert\\s+into|update|delete\\s+from|merge\\s+into)\\s+([\\w.\"$]+)", Pattern.CASE_INSENSITIVE);

    private WrittenTables() {
    }

    /**
     * @param sql the statement
     * @param database the database it runs on, by name
     * @return the table it writes to, as {@code <database>/<table>}; null if it writes to none
     */
    public static String writtenBy(final String sql, final String database) {
        final Matcher written = WRITTEN.matcher(sql);
        if (!written.find()) {
            return null;
        }
        final String named = written.group(1);
        return database + "/" + named.substring(named.lastIndexOf('.') + 1).replace("\"", "").toLowerCase(Locale.ROOT);
    }

    /**
     * Whether the statement, on that database, names a table, given as {@code <database>/<table>}.
     *
     * @param sql the statement
     * @param database the database it runs on, by name
     * @return whether it names the table, as a whole word
     */
    public static boolean isNamedIn(final String sql, final String database, final String table) {
        final String[] parts = table.split("/", -1);
        return parts[0].equals(database) && Pattern.compile("(?<![\\w$])" + Pattern.quote(parts[1]) + "(?![\\w$])",
                Pattern.CASE_INSENSITIVE).matcher(sql).find();
    }
}
