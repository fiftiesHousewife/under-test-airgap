package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.agree;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.Site;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Exits;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.GraphRun;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.HandlerGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.InCaller;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Whether a handler's graph agrees with path reading: each path path reading found is run over the graph, each gate
 * taking the edge whose condition the path holds and either edge where the path says nothing, and the run must reach
 * the path's site. A site of a kind the graph holds no node for, a null use, a saved row or an error added to a list,
 * is left out.
 */
public final class GraphAgreement {

    private static final Set<String> NOT_IN_GRAPH = new HashSet<>(Arrays.asList(Site.NULL_USE, Site.ROW_SAVED));
    private final HandlerGraph graph;
    private final Exits exits;
    private final InCaller inCaller;

    /** @param inCaller how a called method's condition reads in its caller's terms */
    public GraphAgreement(final HandlerGraph graph, final InCaller inCaller) {
        this.graph = graph;
        this.exits = Exits.of(graph);
        this.inCaller = inCaller;
    }

    /** @return whether the graph holds nodes for the site's kind */
    public static boolean isInGraph(final Site site) {
        return site.getThrown() != null && !NOT_IN_GRAPH.contains(site.getKind());
    }

    /** @return each path of a kind the graph holds that no run over it reaches */
    public List<Disagreement> of(final List<PathTo> paths) {
        return paths.stream()
                .filter(p -> isInGraph(p.getSite()))
                .map(this::disagreement)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.toList());
    }

    private Optional<Disagreement> disagreement(final PathTo p) {
        final PathOracle oracle = new PathOracle(p);
        final boolean reached = GraphRun.builder()
                .graph(graph)
                .exits(exits)
                .inCaller(inCaller)
                .holds(oracle)
                .build()
                .first(new SiteGoal(p.getSite()))
                .isPresent();
        return reached ? Optional.empty() : Optional.of(new Disagreement(p, p.getConditions()
                .stream()
                .filter(c -> !oracle.met.contains(c))
                .collect(Collectors.toList())));
    }
}
