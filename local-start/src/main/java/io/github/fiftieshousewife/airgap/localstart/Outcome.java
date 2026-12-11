package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.choosing.CallToUnknownSystem;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Value;

/**
 * How the loop ended: finished (a start became ready, and stayed so, with no call refused) or stopped for a person,
 * with why, what each start found, the stand-ins written, and the last start's calls to systems the settings don't
 * list.
 */
@Value
public class Outcome {
    boolean finished;
    String message;
    @Getter(AccessLevel.PACKAGE) List<String> starts;
    @Getter(AccessLevel.PACKAGE) Map<String, StandIn> standIns;
    @Getter(AccessLevel.PACKAGE) List<CallToUnknownSystem> unknownSystemCalls;

    /** @return what the build tool shows: each start's line, then each stand-in written, with why */
    public List<String> lines() {
        final List<String> lines = new ArrayList<>(starts);
        lines.addAll(written());
        return lines;
    }

    // Returns what the console shows when the loop ends: why, then each stand-in written, with why.
    List<String> endingRows() {
        final List<String> rows = new ArrayList<>();
        rows.add(message);
        rows.addAll(written());
        return rows;
    }

    // Takes line, a line to show before each start's; more, lines to show after it; and evenMore, lines to show after
    // those, before each start's. Returns this outcome with them first.
    Outcome withFirstStarts(final String line, final List<String> more, final List<String> evenMore) {
        final List<String> all = new ArrayList<>(Collections.singletonList(line));
        all.addAll(more);
        all.addAll(evenMore);
        all.addAll(starts);
        return new Outcome(finished, message, all, standIns, unknownSystemCalls);
    }

    private List<String> written() {
        final List<String> lines = new ArrayList<>();
        standIns.forEach((name, standIn) -> lines.add("stand-in " + name + "=" + standIn.shownAs(name) + " ("
                + standIn.getWhy() + ")"));
        return lines;
    }
}
