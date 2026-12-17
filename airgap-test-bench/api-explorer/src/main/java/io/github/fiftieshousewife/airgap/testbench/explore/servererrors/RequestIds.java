package io.github.fiftieshousewife.airgap.testbench.explore.servererrors;

import java.util.Locale;

// The id each request is sent with, counted from 1, after the prefix of the run that sends it where it has one, so
// requests of several runs in one drive keep ids of their own in the agent's records. A drive's prefix is stamped with
// the time it began, so two drives against one application started once keep ids of their own too
final class RequestIds {

    private final String prefix;
    private int sent;
    private int runs;
    private String lastSent = "0";

    RequestIds(final String prefix) {
        this.prefix = prefix;
    }

    String next() {
        sent++;
        lastSent = prefix.isEmpty() ? String.valueOf(sent) : String.format(Locale.ROOT, "%s-%d", prefix, sent);
        return lastSent;
    }

    // The id a request was sent with: the one it already carried, set by the run that sent it, or else the next
    String sentWith(final String carried) {
        if (carried == null) {
            return next();
        }
        lastSent = carried;
        return lastSent;
    }

    // The prefix of the next run within this one, run1, run2 and on, after this run's own prefix where it has one
    String nextRun() {
        runs++;
        return prefix.isEmpty() ? String.format(Locale.ROOT, "run%d", runs)
                : String.format(Locale.ROOT, "%s-run%d", prefix, runs);
    }

    String last() {
        return lastSent;
    }
}
