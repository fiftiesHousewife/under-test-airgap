package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.servers.ParsedRequest;
import io.github.fiftieshousewife.airgap.localstart.servers.RecordedResponses;
import io.github.fiftieshousewife.airgap.localstart.starting.Round;
import io.github.fiftieshousewife.airgap.localstart.starting.StartResult;
import io.github.fiftieshousewife.airgap.localstart.starting.Starter;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import lombok.Builder;

/**
 * Makes an application start on its own, by a loop that repeats the same way every time. Before the first start, each
 * system with a chosen stand-in and the settings that hold its address gets its stand-in. Each start runs under the
 * agent refusing every call it isn't allowed, with the report cleared first. After each, each new system the start
 * reached gets its stand-in, all of them together, in the report's order. It finishes when a start becomes ready, and
 * stays so for a while, with nothing refused but the calls to systems kept refused, and its rounds build nothing new
 * (see {@link Round}): after a start with nothing refused, each round in turn may build something for the next (a
 * database's schema inferred from the SQL it sent; answers for its stand-in servers), and the first that does has the
 * loop start again. It stops, and says why, when a call it has already stood in for is refused again, when a start
 * fails with nothing refused, when a call needs a person (a system not in the list, one whose stand-in isn't chosen, an
 * address built in code), when a start connects to a port on this machine the loop didn't open (see {@link
 * LocalPorts}), or after the most starts allowed.
 */
@Builder
public final class LocalStart {

    private final StandIns standIns;
    private final Starter starter;
    private final File report;
    private final File profile;
    private final int maxStarts;
    @Builder.Default
    private final List<Round> rounds = Collections.emptyList();
    @Builder.Default
    private final LocalPorts localPorts = LocalPorts.none();
    private final Map<String, StandIn> written = new TreeMap<>();
    private final Set<String> handled = new HashSet<>();
    private final List<String> starts = new ArrayList<>();
    private final KeptRefused kept = new KeptRefused();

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
        Files.deleteIfExists(ParsedRequest.fileFor(report).toPath());
        final StartResult result = starter.start();
        final List<RefusedCall> again = new ArrayList<>();
        final List<RefusedCall> fresh = new ArrayList<>();
        kept.without(RefusedCall.in(report), standIns).forEach(call -> (isAgain(call) ? again : fresh).add(call));
        record(number, result, fresh);
        final String stop = stopFor(again);
        if (stop != null) {
            return outcome(false, stop);
        }
        return fresh.isEmpty() ? ended(result) : standInFor(fresh);
    }

    // Why the start stops the loop: it connected to a port on this machine the loop didn't open, or a call was refused
    // again; else null
    private String stopFor(final List<RefusedCall> again) throws IOException {
        final String elsewhere = localPorts.stopFor(report);
        return elsewhere != null || again.isEmpty() ? elsewhere
                : "stopped: still refused after its stand-in was written:" + lines(RefusedCall.whyEachNotTaken(again));
    }

    private void record(final int number, final StartResult result, final List<RefusedCall> fresh) {
        starts.add("start " + number + ": " + (result.isReady() ? "ready" : "not ready") + ", " + fresh.size()
                + " new refused" + lines(fresh));
    }

    // A call already stood in for, by the loop or by the first pass: its stand-in didn't take.
    private boolean isAgain(final RefusedCall call) {
        return handled.contains(call.key()) || standIns.isStoodInFor(call);
    }

    // A start with nothing new refused: started again if a round built something new; else finished if it was ready,
    // stopped if not.
    private Outcome ended(final StartResult result) throws IOException, InterruptedException {
        for (final Round round : rounds) {
            final List<String> built = round.build(result);
            if (!built.isEmpty()) {
                starts.add(round.saying() + lines(built));
                return null;
            }
        }
        return result.isReady() ? outcome(true, "finished: ready, and stayed so, with nothing refused" + unanswered())
                : outcome(false, "stopped: the start failed with no refused call:" + lines(result.getLastOutput())
                        + unanswered());
    }

    // The calls kept refused, the statements a stand-in database failed to run, the explorer's requests answered with a
    // server error, and the requests a stand-in server had no recorded answer for, which may be why a start failed
    private String unanswered() throws IOException {
        final List<String> requests = standIns.unanswered();
        return kept.saying() + FailedStatements.in(report) + ServerErrors.in(report) + (requests.isEmpty() ? ""
                : "\n  A stand-in server answered these with an empty JSON object; record what each should get in "
                + RecordedResponses.FOLDER + ", in a file named for its system:" + lines(requests));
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

    private static String lines(final List<?> items) {
        final StringBuilder text = new StringBuilder();
        items.forEach(item -> text.append("\n  ").append(item));
        return text.toString();
    }
}
