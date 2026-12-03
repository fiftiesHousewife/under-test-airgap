package io.github.fiftieshousewife.airgap.localstart;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.Value;

/**
 * How the loop ended: finished (a start became ready, and stayed so, with nothing refused) or stopped for a person,
 * with why, what each start found, and the stand-ins written.
 */
@Value
public class Outcome {
    boolean finished;
    String message;
    List<String> starts;
    Map<String, StandIn> standIns;

    /** @return what the build tool shows: each start's line, then each stand-in written, with why */
    public List<String> lines() {
        final List<String> lines = new ArrayList<>(starts);
        standIns.forEach((name, standIn) -> lines.add("stand-in " + name + "=" + standIn.shownAs(name) + " ("
                + standIn.getWhy() + ")"));
        return lines;
    }
}
