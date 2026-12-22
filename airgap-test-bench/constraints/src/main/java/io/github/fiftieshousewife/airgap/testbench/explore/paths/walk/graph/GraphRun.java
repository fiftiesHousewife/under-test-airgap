package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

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
 * visited once with the same calls on the way, so loops end. {@code holds} decides a condition, after a check against
 * null its terms decide alone; {@code rowsFound} answers the repository calls it leaves undecided, and
 * {@code sidesTaken} whether a request took a side of a gate it leaves undecided. A throw goes on from the catch block
 * that catches it, as {@code catches} says whether a block for the first type catches the second.
 */
@Builder
public final class GraphRun {

    private final HandlerGraph graph;
    private final Exits exits;
    private final InCaller inCaller;
    private final Function<Condition, Object> holds;
    private final BiPredicate<String, String> catches;
    @Builder.Default
    private final int mostSteps = 200_000;
    @Builder.Default
    private final int deepest = 40;
    @Builder.Default
    private final String toward = Exits.RETURNS;
    @Builder.Default
    private final RowsFound rowsFound = RowsFound.NONE_RECORDED;
    @Builder.Default
    private final Function<Passed, Optional<Boolean>> sidesTaken = ignoredSide -> Optional.empty();

    /** @return the first route the goal, given the route so far, accepts, or none within the steps allowed */
    public Optional<Route> first(final Predicate<Route> goal) {
        return all(goal, 1).stream().findFirst();
    }

    /** @return up to the most given of the routes the goal accepts, each leaving the others somewhere */
    public List<Route> all(final Predicate<Route> goal, final int most) {
        final List<Route> found = new ArrayList<>();
        final Deque<RunState> todo = new ArrayDeque<>();
        final Set<String> seen = new HashSet<>();
        pushInTurn(todo, seen, RunState.starts(graph));
        for (int step = 0; step < mostSteps && !todo.isEmpty() && found.size() < most; step++) {
            final RunState s = todo.pop();
            final Route r = s.route();
            if (goal.test(r)) {
                found.add(r);
            } else {
                pushInTurn(todo, seen, next(s));
            }
        }
        return found;
    }

    // Each place not met before, the preferred first: pushed last, so it is popped first
    private static void pushInTurn(final Deque<RunState> todo, final Set<String> seen, final List<RunState> next) {
        for (int k = next.size() - 1; k >= 0; k--) {
            if (seen.add(next.get(k).key())) {
                todo.push(next.get(k));
            }
        }
    }

    private List<RunState> next(final RunState s) {
        switch (s.getNode().getKind()) {
            case GATE:
                return gateNext(s);
            case CALL:
                return callNext(s);
            case RETURN:
                return s.returned(graph);
            case THROW:
                return s.caught(graph, catches);
            default:
                return Collections.emptyList();
        }
    }

    // Into each method the call runs that has a graph, or the lambda its receiver holds; past it where none is found
    private List<RunState> callNext(final RunState s) {
        if (s.depth() >= deepest) {
            return s.after(graph, s.getNode());
        }
        final List<RunState> into = s.getNode().getTargets().isEmpty() ? s.intoLambda(graph, inCaller)
                : s.getNode()
                        .getTargets()
                        .stream()
                        .filter(t -> !graph.graph(t).getNodes().isEmpty())
                        .flatMap(t -> s.into(graph, t).stream())
                        .collect(Collectors.toList());
        return into.isEmpty() ? s.after(graph, s.getNode()) : into;
    }

    // The edge whose condition holds; else each not ruled out, those reaching a return first; round a loop, the other
    private List<RunState> gateNext(final RunState s) {
        final Set<Edge> before = s.takenHere();
        final List<Passed> sides = s.getNode()
                .getEdges()
                .stream()
                .filter(e -> !before.contains(e))
                .map(e -> Passed.side(s, e, inCaller))
                .collect(Collectors.toList());
        if (!before.isEmpty()) {
            return open(s, sides, Collections.nCopies(sides.size(), null));
        }
        final List<Object> held = sides.stream()
                .map(this::held)
                .collect(Collectors.toList());
        final int taken = held.indexOf(Boolean.TRUE);
        if (taken >= 0) {
            return s.through(graph, sides.get(taken).toBuilder().decided(true).build());
        }
        return open(s, sides, held);
    }

    // As the judge and the rows found decide it; else as the side a request took there shows
    private Object held(final Passed side) {
        final Object judged = Holding.held(side.getInHandler(), holds, rowsFound);
        return judged instanceof Boolean ? judged : sidesTaken.apply(side).<Object>map(taken -> taken).orElse(judged);
    }

    private List<RunState> open(final RunState s, final List<Passed> sides, final List<Object> held) {
        final List<Passed> left = new ArrayList<>();
        for (int k = 0; k < sides.size(); k++) {
            if (!Boolean.FALSE.equals(held.get(k))) {
                final boolean ahead = exits.from(s.getMethod(), sides.get(k).getTaken().getTo()).contains(toward);
                left.add(ahead ? 0 : left.size(), sides.get(k));
            }
        }
        final boolean only = left.size() == 1;
        return left.stream()
                .flatMap(p -> s.through(graph, p.toBuilder().decided(only).build()).stream())
                .collect(Collectors.toList());
    }
}
