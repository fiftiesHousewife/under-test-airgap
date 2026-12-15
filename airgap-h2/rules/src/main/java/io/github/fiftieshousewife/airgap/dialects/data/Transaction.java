package io.github.fiftieshousewife.airgap.dialects.data;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The tables one stand-in connection has written in a transaction it hasn't ended: a table written out from another
 * connection would hold the data before those writes, which only this connection sees until it commits. A connection
 * runs with autocommit on until told otherwise, as JDBC's do, and then each write ends as it runs.
 */
public final class Transaction {

    private static final Pattern ENDING = Pattern.compile("^\\s*(commit|rollback)\\b(?!\\s+to\\b)",
            Pattern.CASE_INSENSITIVE);
    private static final List<String> ENDS = Arrays.asList("commit", "rollback", "close");
    private final Set<String> written = ConcurrentHashMap.newKeySet();
    private volatile boolean autoCommit = true;

    /** A statement on the connection wrote a table, named as {@code <database>/<table>}. */
    public void wrote(final String table) {
        if (!autoCommit) {
            written.add(table);
        }
    }

    /**
     * The tables to write out before a statement runs: the marked ones it names, and the one it writes to, if not
     * among them and not written in this transaction, as nothing has changed it since it was last written out but the
     * request's first state of it must be the one before its write.
     *
     * @param named the marked tables the statement names, none of them written in this transaction
     * @param written the table it writes to, or null
     * @return the tables, the list given with the one written to added
     */
    public List<String> toWriteOut(final List<String> named, final String written) {
        if (written != null && !named.contains(written) && !holds(written)) {
            named.add(written);
        }
        return named;
    }

    /**
     * Whether the connection wrote a table, named as {@code <database>/<table>}, in the transaction still open.
     *
     * @return whether it did
     */
    public boolean holds(final String table) {
        return written.contains(table);
    }

    /**
     * Tells the transaction a call on its connection ran: a commit, a rollback, autocommit set on or the connection
     * closed ends it.
     *
     * @param method the connection's method
     * @param arguments what it was given
     * @return the tables it had written, now ended; none if it didn't end
     */
    public List<String> called(final String method, final Object... arguments) {
        if ("setAutoCommit".equals(method)) {
            autoCommit = isTrue(arguments);
            return autoCommit ? ended() : Collections.<String>emptyList();
        }
        return ENDS.contains(method) ? ended() : Collections.<String>emptyList();
    }

    private static boolean isTrue(final Object... arguments) {
        return arguments != null && arguments.length > 0 && Boolean.TRUE.equals(arguments[0]);
    }

    /**
     * @param sql a statement
     * @return {@code commit} or {@code rollback} if the statement is one, sent as SQL; otherwise nothing
     */
    public static String endedBy(final String sql) {
        final Matcher ending = ENDING.matcher(sql);
        return ending.find() ? ending.group(1).toLowerCase(Locale.ROOT) : "";
    }

    private List<String> ended() {
        final List<String> tables = new ArrayList<>(written);
        written.removeAll(tables);
        return tables;
    }
}
