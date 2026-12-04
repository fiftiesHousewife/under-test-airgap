package io.github.fiftieshousewife.airgap.dialects.jdbc;

import io.github.fiftieshousewife.airgap.dialects.Outcomes;
import java.util.List;
import java.util.regex.Pattern;

// Whether a statement is skipped, and why, each skip told to the outcomes: a skip of the dialect's finds it; it can
// change no rows, the table it updates or deletes from having none; or, once H2 has rejected it, what it would insert
// is surely nothing. The last two hold only as the database is, so a prepared statement is asked again when it runs.
final class Skips {

    private final List<Pattern> patterns;
    private final Lookups database;

    Skips(final List<Pattern> patterns, final Lookups database) {
        this.patterns = patterns;
        this.database = database;
    }

    // Whether a skip finds the statement, or none is given
    boolean isSkippedByRule(final String sql, final Outcomes outcomes) {
        if (sql == null) {
            return true;
        }
        final Pattern skip = finding(sql.trim());
        if (skip != null) {
            outcomes.record(sql, "skipped by " + skip.pattern());
        }
        return skip != null;
    }

    // Whether the statement can change no rows, the table it changes having none
    boolean changesNoRows(final String sql, final Outcomes outcomes) {
        final boolean noOp = NoOps.changesNoRows(sql, database);
        if (noOp) {
            outcomes.record(sql, "skipped: it changes no rows, the table it changes having none");
        }
        return noOp;
    }

    // Whether a statement H2 rejected changes nothing as the database is
    boolean isNoOpAfterAll(final String sql, final Outcomes outcomes) {
        if (NoOps.insertsNoRows(sql, database)) {
            outcomes.record(sql, "skipped after H2 rejected it: what it inserts is surely nothing");
            return true;
        }
        final boolean noRows = NoOps.changesNoRows(sql, database);
        if (noRows) {
            outcomes.record(sql, "skipped after H2 rejected it, while the table it changes has no rows");
        }
        return noRows;
    }

    boolean isNothingNow(final String sql) {
        return NoOps.changesNoRows(sql, database) || NoOps.insertsNoRows(sql, database);
    }

    private Pattern finding(final String sql) {
        for (final Pattern skip : patterns) {
            if (skip.matcher(sql).find()) {
                return skip;
            }
        }
        return null;
    }
}
