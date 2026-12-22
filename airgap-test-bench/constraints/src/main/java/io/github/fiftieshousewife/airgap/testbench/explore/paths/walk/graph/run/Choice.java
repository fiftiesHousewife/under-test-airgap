package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run;

import java.util.List;
import java.util.Map;
import lombok.Value;

/** A body the walk to a return chose: the route it takes there, null where none was found, and each edit made. */
@Value
public class Choice {
    Map<String, Object> body;
    Route route;
    List<String> edits;
}
