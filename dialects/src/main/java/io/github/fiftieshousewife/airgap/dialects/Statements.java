package io.github.fiftieshousewife.airgap.dialects;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

import java.util.regex.Pattern;

/**
 * What happens to each statement on one stand-in connection before H2 sees it: skipped, if a skip finds it or it can
 * change nothing in the database as it is; otherwise rewritten by the dialect's rules, and a dropped constraint given
 * H2's name for it where the dialect's database names constraints itself. After H2 rejects one, the rules for that
 * error rewrite it, to be tried once more.
 */
@SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "A dialect's rules, read once and never changed")
public final class Statements {

    private final Dialect dialect;
    private final Lookups database;
    private final boolean namesConstraints;

    /**
     * @param dialect the dialect's rules
     * @param connection the stand-in's own connection, for what it says about itself
     */
    public Statements(final Dialect dialect, final Object connection) {
        this.dialect = dialect;
        this.database = new Lookups(connection);
        this.namesConstraints = dialect.isNamingConstraints();
    }

    /**
     * @param sql a statement the application sent
     * @return the statement for H2, or null to skip it
     * @throws Exception if the stand-in can't be asked about itself
     */
    public String apply(final String sql) throws Exception {
        if (isSkippedWhole(sql)) {
            return null;
        }
        String rewritten = sql;
        for (final Rule rule : dialect.always()) {
            rewritten = rule.applyTo(rewritten);
        }
        return namesConstraints ? ConstraintNames.renamed(rewritten, database) : rewritten;
    }

    /**
     * @param code the error H2 gave
     * @param sql the statement it rejected
     * @return the statement rewritten by the rules for that error, or null if none changes it
     */
    public String afterError(final int code, final String sql) {
        String rewritten = sql;
        for (final Rule rule : dialect.getRules()) {
            if (rule.getOnError() == code) {
                rewritten = rule.applyTo(rewritten);
            }
        }
        return rewritten.equals(sql) ? null : rewritten;
    }

    /**
     * @param sql a statement H2 rejected
     * @return whether it can be skipped all the same, since what it would insert is surely nothing
     */
    public boolean isNoOpAfterAll(final String sql) {
        return NoOps.insertsNoRows(sql, database);
    }

    // Whether the statement is skipped as it is: none given, a skip finds it, or it can change no rows
    private boolean isSkippedWhole(final String sql) {
        return sql == null || isSkipped(sql) || NoOps.changesNoRows(sql, database);
    }

    private boolean isSkipped(final String sql) {
        final String trimmed = sql.trim();
        for (final Pattern skip : dialect.getSkips()) {
            if (skip.matcher(trimmed).find()) {
                return true;
            }
        }
        return false;
    }
}
