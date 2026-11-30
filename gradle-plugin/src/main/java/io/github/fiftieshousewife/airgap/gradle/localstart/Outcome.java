package io.github.fiftieshousewife.airgap.gradle.localstart;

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
}
