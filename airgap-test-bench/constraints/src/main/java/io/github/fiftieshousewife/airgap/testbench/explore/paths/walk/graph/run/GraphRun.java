package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Exits;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.HandlerGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.InCaller;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.RoundJudge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * Runs a body over a handler's graph: each gate takes the edge whose condition, in the handler's terms, holds; a call
 * goes into the method it runs and back. A gate left undecided goes either way, the side that can reach a return, or
 * the exception {@code toward} names, first. The first run that stops where the goal says is the route. Each place is
 * visited once with the same calls on the way and the same loops' passes, so loops end; a loop over a list's items is
 * gone round once for each item, the item bound for the pass. {@code judge} decides a condition, after a check against
 * null its terms decide alone; {@code rowsFound} answers the repository calls it leaves undecided, and
 * {@code sidesTaken} whether a request took a side of a gate it leaves undecided. A throw goes on from the catch block
 * that catches it, as {@code catches} says whether a block for the first type catches the second.
 */
@Builder
public final class GraphRun {

    final HandlerGraph graph;
    final Exits exits;
    final InCaller inCaller;
    final RoundJudge judge;
    @Builder.Default
    final String toward = Exits.RETURNS;
    @Builder.Default
    final RowsFound rowsFound = RowsFound.NONE_RECORDED;
    @Builder.Default
    final Function<Passed, Optional<Boolean>> sidesTaken = ignoredSide -> Optional.empty();
    private final BiPredicate<String, String> catches;
    @Builder.Default
    private final int mostSteps = 200_000;
    @Builder.Default
    private final int deepest = 40;

    /** @return the first route the goal, given the route so far, accepts, or none within the steps allowed */
    public Optional<Route> first(final Predicate<Route> goal) {
        return all(goal, 1).stream().findFirst();
    }

    /** @return up to the most given of the routes the goal accepts, each leaving the others somewhere */
    public List<Route> all(final Predicate<Route> goal, final int most) {
        final List<Route> found = new ArrayList<>();
        final Deque<RunState> todo = new ArrayDeque<>();
        final Set<Object> seen = new HashSet<>();
        pushInTurn(todo, seen, RunState.starts(graph));
        for (int step = 0; step < mostSteps && !todo.isEmpty() && found.size() < most; step++) {
            final RunState s = todo.pop();
            final List<RunState> on = next(s);
            final Route r = s.route(on.isEmpty());
            if (goal.test(r)) {
                found.add(r);
            } else {
                pushInTurn(todo, seen, on);
            }
        }
        return found;
    }

    // Each place not met before, the preferred first: pushed last, so it is popped first
    private static void pushInTurn(final Deque<RunState> todo, final Set<Object> seen, final List<RunState> next) {
        for (int k = next.size() - 1; k >= 0; k--) {
            if (seen.add(next.get(k).key())) {
                todo.push(next.get(k));
            }
        }
    }

    private List<RunState> next(final RunState s) {
        switch (s.getNode().getKind()) {
            case GATE:
                return new Gating(this).next(s);
            case CALL:
                return callNext(s);
            case RETURN:
                return Leaving.returned(s, graph);
            case THROW:
                return Leaving.caught(s, graph, catches);
            default:
                return Collections.emptyList();
        }
    }

    // Into each method the call runs that has a graph, or the lambda its receiver holds; past it where none is found
    private List<RunState> callNext(final RunState s) {
        if (s.depth() >= deepest) {
            return s.after(graph, s.getNode());
        }
        final List<RunState> into = s.getNode().getTargets().isEmpty() ? LambdaLookup.into(s, graph, inCaller)
                : s.getNode()
                        .getTargets()
                        .stream()
                        .filter(t -> !graph.graph(t).getNodes().isEmpty())
                        .flatMap(t -> s.into(graph, t).stream())
                        .collect(Collectors.toList());
        return into.isEmpty() ? s.after(graph, s.getNode()) : into;
    }

    /** Builds a run. */
    public static final class GraphRunBuilder {

        /** @return the builder, judging each condition alone, with no list's items counted */
        public GraphRunBuilder holds(final Function<Condition, Object> holds) {
            this.judge = RoundJudge.of(holds);
            return this;
        }
    }
}
