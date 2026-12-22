package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.MethodSummary;

public final class GraphFixtures {

    private GraphFixtures() {
    }

    public static HandlerGraph graphRead(final Walker w, final MethodRef handler) {
        w.paths(handler.getOwner(), handler.getName(), handler.getDesc());
        return HandlerGraph.of(handler, m -> {
            final MethodSummary s = w.readSummary(m);
            return s == null ? null : s.getGraph();
        });
    }
}
