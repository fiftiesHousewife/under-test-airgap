package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Translating;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.MethodSummary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.GraphRun;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import java.util.Optional;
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
        return runOver(w, g).judge((c, ignoredRounds) -> holds.apply(c)).build();
    }

    public static GraphRun.GraphRunBuilder runOver(final Walker w, final HandlerGraph g) {
        return GraphRun.builder()
                .graph(g)
                .exits(Exits.of(g, w.outcomes()::catches))
                .catches(w.outcomes()::catches)
                .inCaller(new Translating(w, g.handler()));
    }

    // The last gate on the first route to a throw of the type, every condition left open
    public static Optional<Condition> gateBefore(final MethodRef handler, final String thrown) {
        return routeTo(handler, thrown).map(GraphFixtures::lastGate);
    }

    // The first route to a throw of the type, every condition left open
    public static Optional<Route> routeTo(final MethodRef handler, final String thrown) {
        final Walker w = WalkFixtures.walker();
        return ending(run(w, graphRead(w, handler), c -> c), thrown);
    }

    static Condition lastGate(final Route r) {
        return r.getGates()
                .get(r.getGates().size() - 1)
                .getInHandler();
    }

    public static Optional<Route> ending(final GraphRun run, final String thrown) {
        return run.first(r -> r.getEnd().getKind() == NodeKind.THROW && thrown.equals(r.getEnd().thrownType()));
    }
}
