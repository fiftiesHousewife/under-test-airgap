package io.github.fiftieshousewife.airgap.dialects;

/**
 * What the rules did to each statement they changed or skipped, as they did it: for a ledger of a replayed migration,
 * and for the record a reviewer reads of what was changed to make an application run. A statement passed through
 * unchanged isn't told. {@code NONE} is told nothing: what a stand-in records when nobody asked.
 */
@FunctionalInterface
public interface Outcomes {

    Outcomes NONE = (ignoredSql, ignoredOutcome) -> { };

    /**
     * @param sql the statement as it was when the rule met it
     * @param outcome what happened to it: {@code rewritten by <rule>}, {@code skipped by <skip>}, and the like
     */
    void record(String sql, String outcome);
}
