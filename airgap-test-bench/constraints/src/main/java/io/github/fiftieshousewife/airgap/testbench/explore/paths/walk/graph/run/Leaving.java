package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Catch;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.HandlerGraph;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;

// Where a run goes once its method returns or throws
final class Leaving {

    private Leaving() {
    }

    // Back in the caller, on from its call; none once the handler returns
    static List<RunState> returned(final RunState s, final HandlerGraph graph) {
        return s.getCalls() == null ? Collections.emptyList()
                : s.outOfCall().after(graph, s.getCalls().head.getCall());
    }

    // On from the catch block that catches what the node throws: one around the throw, then around each call on the
    // way back out; none where the handler throws it
    static List<RunState> caught(final RunState s, final HandlerGraph graph,
            final BiPredicate<String, String> catches) {
        final String type = s.getNode().thrownType();
        for (RunState at = s; at != null; at = at.getCalls() == null ? null : at.outOfCall()) {
            final Optional<Catch> c = Catch.taking(at.getNode(), type, catches);
            if (c.isPresent()) {
                return at.at(graph, c.get().getTo());
            }
        }
        return Collections.emptyList();
    }
}
