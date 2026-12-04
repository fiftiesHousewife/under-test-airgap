package io.github.fiftieshousewife.airgap.dialects.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.Dialect;
import io.github.fiftieshousewife.airgap.dialects.Outcomes;
import io.github.fiftieshousewife.airgap.dialects.Rule;
import java.util.List;
import java.util.regex.Pattern;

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
    private final Lookups database;
    private final ConstraintNaming naming;
    private Outcomes outcomes = Outcomes.NONE;

    /**
     * @param dialect the dialect's rules
     * @param connection the stand-in's own connection, for what it says about itself
     */
    public Statements(final Dialect dialect, final Object connection) {
        this.dialect = dialect;
        this.always = dialect.always();
        this.database = new Lookups(connection);
        this.naming = dialect.isNamingConstraints() ? new ConstraintNaming(database) : null;
    }

    /**
     * @param told told what the rules do to each statement they change or skip
     * @return these statements, telling it
     */
    public Statements recordingTo(final Outcomes told) {
        this.outcomes = told;
        return this;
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

    /**
     * @param sql a statement H2 has run
     * @throws Exception if the stand-in can't be asked about itself, or a constraint it named itself can't be renamed
     */
    public void ran(final String sql) throws Exception {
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

    /**
     * @param sql a statement H2 rejected
     * @return whether it can be skipped all the same, since what it would insert is surely nothing
     */
    public boolean isNoOpAfterAll(final String sql) {
        final boolean noOp = NoOps.insertsNoRows(sql, database);
        if (noOp) {
            outcomes.record(sql, "skipped after H2 rejected it: what it inserts is surely nothing");
        }
        return noOp;
    }

    // Whether the statement is skipped as it is: none given, a skip finds it, or it can change no rows
    private boolean isSkippedWhole(final String sql) {
        if (sql == null) {
            return true;
        }
        final Pattern skip = skipFinding(sql.trim());
        if (skip != null) {
            outcomes.record(sql, "skipped by " + skip.pattern());
            return true;
        }
        final boolean noOp = NoOps.changesNoRows(sql, database);
        if (noOp) {
            outcomes.record(sql, "skipped: it changes no rows, the table it changes having none");
        }
        return noOp;
    }

    private Pattern skipFinding(final String sql) {
        for (final Pattern skip : dialect.getSkips()) {
            if (skip.matcher(sql).find()) {
                return skip;
            }
        }
        return null;
    }
}
