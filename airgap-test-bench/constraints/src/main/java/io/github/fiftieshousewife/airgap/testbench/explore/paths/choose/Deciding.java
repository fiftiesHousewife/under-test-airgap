package io.github.fiftieshousewife.airgap.testbench.explore.paths.choose;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.Verdict;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// An undecided path's first edit that clears it, leaves fewer undecided and no more firing
final class Deciding {

    private final List<PathTo> paths;
    private final Judge judge;

    Deciding(final List<PathTo> paths, final Judge judge) {
        this.paths = paths;
        this.judge = judge;
    }

    Object of(final int path, final Object body, final List<String> log) {
        final Tally now = Tally.of(paths, body, judge);
        for (final Map.Entry<String, Object> each : new Candidates(judge).of(paths.get(path), body).entrySet()) {
            final Tally then = Tally.of(paths, each.getValue(), judge);
            if (then.of(path) == Verdict.CLEAR && then.decidesMoreThan(now)) {
                log.add(String.format(Locale.ROOT, "%s to decide %s", each.getKey(), paths.get(path).getSite()));
                return each.getValue();
            }
        }
        return body;
    }
}
