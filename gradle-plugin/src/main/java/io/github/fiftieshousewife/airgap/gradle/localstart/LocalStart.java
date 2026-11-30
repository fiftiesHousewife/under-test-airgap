package io.github.fiftieshousewife.airgap.gradle.localstart;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import lombok.Builder;

/**
 * Makes an application start on its own, by a loop that repeats the same way every time. Before the first start,
 * each system with a chosen stand-in and the settings that hold its address gets its stand-in. Each start runs under
 * the agent refusing every call it isn't allowed, with the report cleared first. After each, each new system the start
 * reached gets its stand-in, all of them together, in the report's order. It finishes when a start becomes ready, and
 * stays so for a while, with nothing refused; it stops, and says why, when a call it has already stood in for is
 * refused again, when a start fails with nothing refused, when a call needs a person (a system not in the list, one
 * whose stand-in isn't chosen, an address built in code), or after the most starts allowed.
 */
@Builder
public final class LocalStart {

    private final StandIns standIns;
    private final Starter starter;
    private final File report;
    private final File profile;
    private final int maxStarts;
    private final Map<String, StandIn> written = new TreeMap<>();
    private final Set<String> handled = new HashSet<>();
    private final List<String> starts = new ArrayList<>();

    /**
     * @return how the loop ended
     * @throws IOException if the profile or the report can't be written or read, or the application started
     * @throws InterruptedException if the build is stopped
     */
    public Outcome run() throws IOException, InterruptedException {
        written.putAll(standIns.firstPass());
        for (int number = 1; number <= maxStarts; number++) {
            final Outcome ended = once(number);
            if (ended != null) {
                return ended;
            }
        }
        return outcome(false, "stopped: still refusing calls after " + maxStarts + " starts");
    }

    // One start; returns how the loop ended, or null to start again.
    private Outcome once(final int number) throws IOException, InterruptedException {
        ProfileFile.write(profile, written);
        Files.deleteIfExists(report.toPath());
        final StartResult result = starter.start();
        final List<RefusedCall> again = new ArrayList<>();
        final List<RefusedCall> fresh = new ArrayList<>();
        for (final RefusedCall call : RefusedCall.in(report)) {
            (isAgain(call) ? again : fresh).add(call);
        }
        record(number, result, fresh);
        if (!again.isEmpty()) {
            return outcome(false, "stopped: still refused after its stand-in was written:" + lines(reasons(again)));
        }
        return fresh.isEmpty() ? ended(result) : standInFor(fresh);
    }

    private void record(final int number, final StartResult result, final List<RefusedCall> fresh) {
        starts.add("start " + number + ": " + (result.isReady() ? "ready" : "not ready") + ", " + fresh.size()
                + " new refused" + lines(fresh));
    }

    // A call already stood in for, by the loop or by the first pass: its stand-in didn't take.
    private boolean isAgain(final RefusedCall call) {
        return handled.contains(call.key()) || standIns.isStoodInFor(call);
    }

    // A start with nothing new refused: finished if it was ready, and stopped otherwise.
    private Outcome ended(final StartResult result) {
        return result.isReady() ? outcome(true, "finished: ready, and stayed so, with nothing refused")
                : outcome(false, "stopped: the start failed with no refused call:" + lines(result.getLastOutput()));
    }

    private Outcome standInFor(final List<RefusedCall> fresh) {
        final List<String> stops = new ArrayList<>();
        for (final RefusedCall call : fresh) {
            final Decision decision = standIns.decide(call);
            if (decision.isStop()) {
                stops.add(call + ": " + decision.getStopReason());
            } else {
                written.putAll(decision.getSettings());
                handled.add(call.key());
            }
        }
        return stops.isEmpty() ? null : outcome(false, "stopped, for a person:" + lines(stops));
    }

    private Outcome outcome(final boolean finished, final String message) {
        return new Outcome(finished, message, new ArrayList<>(starts), new TreeMap<>(written));
    }

    private static List<String> reasons(final List<RefusedCall> calls) {
        final List<String> reasons = new ArrayList<>();
        calls.forEach(call -> reasons.add(call.whyNotTaken()));
        return reasons;
    }

    private static String lines(final List<?> items) {
        final StringBuilder text = new StringBuilder();
        items.forEach(item -> text.append("\n  ").append(item));
        return text.toString();
    }
}
