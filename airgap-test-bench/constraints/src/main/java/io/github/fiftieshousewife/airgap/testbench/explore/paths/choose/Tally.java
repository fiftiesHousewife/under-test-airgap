package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.Verdict;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.Verdicts;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// Each path's verdict for one body, and how many fire and how many are undecided
final class Tally {

    private final List<Verdict> verdicts;

    private Tally(final List<Verdict> verdicts) {
        this.verdicts = Collections.unmodifiableList(verdicts);
    }

    static Tally of(final List<PathTo> paths, final Object body, final Judge judge) {
        final Verdicts verdictsFor = judge.of(body);
        final List<Verdict> verdicts = new ArrayList<>();
        paths.forEach(path -> verdicts.add(verdictsFor.of(path)));
        return new Tally(verdicts);
    }

    Verdict of(final int path) {
        return verdicts.get(path);
    }

    long count(final Verdict verdict) {
        return verdicts.stream().filter(verdict::equals).count();
    }

    // Whether a path before this one, which was clear before, fires now: an edit that does so moves the failure
    // forward to a check the request meets earlier, and repairs nothing. One only decided by the edit doesn't count
    boolean firesBefore(final int path, final Tally before) {
        for (int each = 0; each < path; each++) {
            if (before.of(each) == Verdict.CLEAR && of(each) == Verdict.FIRES) {
                return true;
            }
        }
        return false;
    }

    // Fewer paths undecided, and no more firing
    boolean decidesMoreThan(final Tally other) {
        return count(Verdict.UNDECIDED) < other.count(Verdict.UNDECIDED)
                && count(Verdict.FIRES) <= other.count(Verdict.FIRES);
    }

    List<Verdict> all() {
        return verdicts;
    }
}
