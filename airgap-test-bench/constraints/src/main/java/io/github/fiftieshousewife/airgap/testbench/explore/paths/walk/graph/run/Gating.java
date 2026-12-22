package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Edge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.Rounds;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

// Where a run goes on from a gate: a loop's test by its list's items, else the side the judge decides, else each side
// not ruled out
final class Gating {

    private final GraphRun run;

    Gating(final GraphRun run) {
        this.run = run;
    }

    // The edge whose condition holds; else each not ruled out, those reaching a return first; round a loop, the other
    List<RunState> next(final RunState s) {
        return new Rounding(run.graph, run.inCaller, run.judge).next(s).orElseGet(() -> judged(s));
    }

    private List<RunState> judged(final RunState s) {
        final Set<Edge> before = s.takenHere();
        final List<Passed> sides = s.getNode()
                .getEdges()
                .stream()
                .filter(e -> !before.contains(e))
                .map(e -> Passed.side(s, e, run.inCaller))
                .collect(Collectors.toList());
        if (!before.isEmpty()) {
            return open(s, sides, Collections.nCopies(sides.size(), null));
        }
        final List<Object> held = sides.stream()
                .map(side -> held(side, s.getRounds()))
                .collect(Collectors.toList());
        final int taken = held.indexOf(Boolean.TRUE);
        if (taken >= 0) {
            return s.through(run.graph, sides.get(taken).toBuilder().decided(true).build());
        }
        return open(s, sides, held);
    }

    // As the judge and the rows found decide it; else as the side a request took there shows
    private Object held(final Passed side, final Rounds rounds) {
        final Object judged = Holding.held(side.getInHandler(), c -> run.judge.holds(c, rounds), run.rowsFound);
        return judged instanceof Boolean ? judged
                : run.sidesTaken.apply(side).<Object>map(taken -> taken).orElse(judged);
    }

    private List<RunState> open(final RunState s, final List<Passed> sides, final List<Object> held) {
        final List<Passed> left = new ArrayList<>();
        for (int k = 0; k < sides.size(); k++) {
            if (!Boolean.FALSE.equals(held.get(k))) {
                final boolean ahead = run.exits.from(s.getMethod(), sides.get(k).getTaken().getTo())
                        .contains(run.toward);
                left.add(ahead ? 0 : left.size(), sides.get(k));
            }
        }
        final boolean only = left.size() == 1;
        return left.stream()
                .flatMap(p -> s.through(run.graph, p.toBuilder().decided(only).build()).stream())
                .collect(Collectors.toList());
    }
}
