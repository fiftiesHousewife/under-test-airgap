package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.Verdict;
import java.util.Map;
import lombok.Value;

// One edit tried for a firing path: what it changed, the body it gives, that path's verdict then, and how many fire
@Value
class Edit {

    String what;
    Object body;
    Verdict verdict;
    long firing;

    static Edit of(final Map.Entry<String, Object> candidate, final Tally tally, final int path) {
        return new Edit(candidate.getKey(), candidate.getValue(), tally.of(path), tally.count(Verdict.FIRES));
    }

    // Clearing the path beats leaving it undecided; then fewer firing wins. An undecided one must not add any
    boolean isBetterThan(final Edit best, final long firingBefore) {
        if (verdict == Verdict.FIRES || verdict == Verdict.UNDECIDED && firing > firingBefore) {
            return false;
        }
        return best == null || rank() < best.rank();
    }

    private long rank() {
        return (verdict == Verdict.CLEAR ? 0 : 1_000_000L) + firing;
    }
}
