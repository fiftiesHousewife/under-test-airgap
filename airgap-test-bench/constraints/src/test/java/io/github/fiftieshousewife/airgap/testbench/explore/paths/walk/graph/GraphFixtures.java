package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Translating;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.MethodSummary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import java.util.function.Function;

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

    public static GraphRun run(final Walker w, final HandlerGraph g, final Function<Condition, Object> holds) {
        return GraphRun.builder()
                .graph(g)
                .exits(Exits.of(g, w.outcomes()::catches))
                .catches(w.outcomes()::catches)
                .inCaller(new Translating(w))
                .holds(holds)
                .build();
    }
}
