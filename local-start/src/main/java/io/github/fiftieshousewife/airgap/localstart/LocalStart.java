package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.settings.CachesOff;
import io.github.fiftieshousewife.airgap.localstart.choosing.CallToUnknownSystem;
import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.servers.ParsedRequest;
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

// Starts the application under the agent, stands in for each new system it reached, and starts again, until it is
// ready with nothing new refused and its rounds build nothing new (see Round), or it stops for a person.
@Builder
final class LocalStart {

    private final StandIns standIns;
    private final Starter starter;
    private final File report;
    private final File profile;
    private final int maxStarts;
    @Builder.Default
    private final List<Round> rounds = Collections.emptyList();
    @Builder.Default
    private final LocalPorts localPorts = LocalPorts.none();
    @Builder.Default
    private final Progress progress = Progress.NONE;
    private final Map<String, StandIn> written = new TreeMap<>();
    private final Set<String> handled = new HashSet<>();
    private final List<String> starts = new ArrayList<>();
    private final KeptRefused kept = new KeptRefused();
    private final List<CallToUnknownSystem> unknownSystemCalls = new ArrayList<>();

    // Returns how the loop ended. Throws IOException if the profile or the report can't be written or read, or the
    // application started. Throws InterruptedException if the build is stopped.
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

    private Outcome once(final int number) throws IOException, InterruptedException {
        final Map<String, StandIn> profiled = new TreeMap<>(written);
        CachesOff.settings().forEach((name, value) -> profiled.putIfAbsent(name, new StandIn(value, CachesOff.WHY)));
        ProfileFile.write(profile, profiled);
        Files.deleteIfExists(report.toPath());
        Files.deleteIfExists(ParsedRequest.fileFor(report).toPath());
        progress.began(number);
        tellFirstPassOnce(number);
        final StartResult result = starter.start();
        final List<RefusedCall> again = new ArrayList<>();
        final List<RefusedCall> fresh = new ArrayList<>();
        kept.without(RefusedCall.in(report), standIns).forEach(call -> (isAgain(call) ? again : fresh).add(call));
        record(number, result, fresh);
        final String stop = stopFor(again);
        if (stop != null) {
            return outcome(false, stop);
        }
        return fresh.isEmpty() ? ended(result) : standInFor(fresh, result.isReady());
    }

    // A port on this machine the loop didn't open, or a call refused again; else null
    private String stopFor(final List<RefusedCall> again) throws IOException {
        final String elsewhere = localPorts.stopFor(report);
        return elsewhere != null || again.isEmpty() ? elsewhere
                : "stopped: still refused after its stand-in was written:" + lines(RefusedCall.whyEachNotTaken(again));
    }

    private void record(final int number, final StartResult result, final List<RefusedCall> fresh) {
        starts.add("launch " + number + ": " + (result.isReady() ? "ready" : "not ready") + ", " + fresh.size()
                + " new calls blocked" + lines(fresh));
        progress.row((result.isReady() ? "[ok] ready" : "[!] not ready") + ", " + fresh.size() + " new calls blocked");
    }

    private boolean isAgain(final RefusedCall call) {
        return handled.contains(call.key()) || standIns.isStoodInFor(call);
    }

    private Outcome ended(final StartResult result) throws IOException, InterruptedException {
        final Endings endings = Endings.builder().rounds(rounds).standIns(standIns).report(report).kept(kept)
                .progress(progress).build();
        final String rebuilt = endings.rebuilt(result);
        if (rebuilt != null) {
            starts.add(rebuilt);
            return null;
        }
        return outcome(result.isReady(), endings.message(result));
    }

    private static String rowFor(final Decision decision) {
        if (decision.isUnknownSystem()) {
            return "not in the settings";
        }
        return decision.isStop() ? "for a person" : "stood in: " + String.join(", ", decision.getSettings().keySet());
    }

    private void tellFirstPassOnce(final int number) {
        if (number == 1 && !written.isEmpty()) {
            progress.row("[=] " + written.size() + " settings written for the stand-ins the settings choose");
        }
    }

    private Outcome standInFor(final List<RefusedCall> fresh, final boolean ready) {
        final List<String> stops = new ArrayList<>();
        fresh.forEach(call -> decideFor(call, stops, ready));
        return stops.isEmpty() ? null : outcome(false, "stopped, for a person:" + lines(stops));
    }

    private void decideFor(final RefusedCall call, final List<String> stops, final boolean ready) {
        final Decision decision = standIns.decide(call);
        progress.row("[x] " + call.getTarget() + " -> " + rowFor(decision));
        if (decision.isUnknownSystem()) {
            unknownSystemCalls.add(call.toUnknownSystemCall(ready));
        }
        if (decision.isStop()) {
            stops.add(call + ": " + decision.getStopReason());
        } else {
            written.putAll(decision.getSettings());
            handled.add(call.key());
        }
    }

    private Outcome outcome(final boolean finished, final String message) {
        return new Outcome(finished, message, new ArrayList<>(starts), new TreeMap<>(written),
                new ArrayList<>(unknownSystemCalls));
    }

    static String lines(final List<?> items) {
        final StringBuilder text = new StringBuilder();
        items.forEach(item -> text.append("\n  ").append(item));
        return text.toString();
    }
}
