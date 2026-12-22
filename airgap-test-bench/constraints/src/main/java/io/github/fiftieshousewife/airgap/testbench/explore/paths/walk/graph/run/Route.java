package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Node;
import java.util.List;
import lombok.Builder;
import lombok.Value;

/**
 * A run over the graph: the gates it passed, in order, and the node it stopped at, in the method given, with the
 * number of calls it is inside, none in the handler, and whether it stopped where the handler throws, at a throw no
 * catch block around it or around a call on the way back out takes.
 */
@Value
@Builder
public class Route {
    List<Passed> gates;
    MethodRef method;
    Node end;
    int depth;
    boolean thrownOut;
}
