package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.util.List;
import lombok.Value;

/**
 * A run over the graph: the gates it passed, in order, and the node it stopped at, in the method given, with the
 * number of calls it is inside, none in the handler.
 */
@Value
public class Route {
    List<Passed> gates;
    MethodRef method;
    Node end;
    int depth;
}
