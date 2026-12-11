package io.github.fiftieshousewife.airgap.dialects.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.Outcomes;
import io.github.fiftieshousewife.airgap.dialects.Rule;
import java.util.List;

/**
 * What happens to each statement on one stand-in connection before H2 sees it: skipped, if a skip finds it or it can
 * change nothing in the database as it is; otherwise rewritten by the dialect's rules. Once H2 has run one that makes
 * or changes a table, each constraint H2 named itself is given the name the dialect's database would have given it,
 * where that database names constraints itself. After H2 rejects one, the rules for that error rewrite it, to be
 * tried once more.
 */
@SuppressFBWarnings(value = {"EI_EXPOSE_REP2", "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION"},
        justification = "A dialect's rules, read once and never changed; what the stand-in throws when asked about"
                + " itself is thrown as it is")
public final class Statements {

    private final Dialect dialect;
    private final List<Rule> always;
    private final Skips skips;
    private final ConstraintNaming naming;
    private Outcomes outcomes = Outcomes.NONE;

    /**
     * @param dialect the dialect's rules
     * @param connection the stand-in's own connection, for what it says about itself
     */
    public Statements(final Dialect dialect, final Object connection) {
        this.dialect = dialect;
        this.always = dialect.always();
        final Lookups database = new Lookups(connection);
        this.skips = new Skips(dialect.getSkips(), database);
        this.naming = dialect.isNamingConstraints() ? new ConstraintNaming(database) : null;
    }

    // Takes told, told what the rules do to each statement they change or skip. Returns these statements, telling it.
    Statements recordingTo(final Outcomes told) {
        this.outcomes = told;
        return this;
    }

    /**
     * @param sql a statement the application sent
     * @return the statement for H2, or null to skip it: a skip finds it, or it can change no rows as the database is
     * @throws Exception if the stand-in can't be asked about itself
     */
    public String apply(final String sql) throws Exception {
        return skips.isSkippedByRule(sql, outcomes) || skips.changesNoRows(sql, outcomes) ? null : rewritten(sql);
    }

    // Takes sql, a statement the application prepares, which may run once the database has changed. Returns the
    // statement for H2, or null to skip it: a skip finds it; what the database holds now doesn't count.
    String applyRules(final String sql) {
        return skips.isSkippedByRule(sql, outcomes) ? null : rewritten(sql);
    }

    private String rewritten(final String sql) {
        String rewritten = sql;
        for (final Rule rule : always) {
            rewritten = applied(rule, rewritten, "rewritten by ");
        }
        return rewritten;
    }

    private String applied(final Rule rule, final String sql, final String how) {
        final String changed = rule.applyTo(sql);
        if (!changed.equals(sql)) {
            outcomes.record(sql, how + rule);
        }
        return changed;
    }

    // Takes sql, a statement H2 has run. Throws Exception if the stand-in can't be asked about itself, or a constraint
    // it named itself can't be renamed.
    void ran(final String sql) throws Exception {
        if (naming != null && sql != null) {
            naming.after(sql);
        }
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
                rewritten = applied(rule, rewritten, "rewritten after error " + code + " by ");
            }
        }
        return rewritten.equals(sql) ? null : rewritten;
    }

    // Takes sql, a statement H2 rejected. Returns whether it can be skipped all the same, since it changes nothing as
    // the database is: what it would insert is surely nothing, or the table it updates or deletes from has no rows.
    boolean isNoOpAfterAll(final String sql) {
        return skips.isNoOpAfterAll(sql, outcomes);
    }

    // Takes sql, a statement skipped after H2 rejected it. Returns whether it still changes nothing, as the database is
    // now.
    boolean isNothingNow(final String sql) {
        return skips.isNothingNow(sql);
    }
}
