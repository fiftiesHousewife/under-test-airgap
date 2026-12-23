package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.HandlerGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.InCaller;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Node;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.LoopHead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.Round;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.RoundJudge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.Rounds;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

// A loop over a list's items or the body's keys, at its test: into the loop for the next pass, its item bound, while
// the list has an item at that pass, else out of it, its last pass kept. A list the judge can't count leaves the test
// to be judged as any gate is
final class Rounding {

    private final HandlerGraph graph;
    private final InCaller inCaller;
    private final RoundJudge judge;

    Rounding(final HandlerGraph graph, final InCaller inCaller, final RoundJudge judge) {
        this.graph = graph;
        this.inCaller = inCaller;
        this.judge = judge;
    }

    Optional<List<RunState>> next(final RunState s) {
        final LoopHead head = s.getNode().getLoop();
        final Term item = head == null ? null : s.inHandler(head.getItem(), inCaller);
        if (!isRounded(item)) {
            return Optional.empty();
        }
        final Rounds outside = s.getRounds().outside(s.getNode(), s.getCalls());
        final Object count = judge.items((Each) item, outside);
        if (!(count instanceof Integer)) {
            return Optional.empty();
        }
        final Round r = round(s, (Each) item, outside);
        final boolean into = r.getPass() < (Integer) count;
        return Optional.of(sides(s.withRounds(into ? outside.round(r)
                : outside.ended(r.toBuilder()
                        .pass(r.getPass() - 1)
                        .held(s.getRounds().held().get(item))
                        .build())), into));
    }

    // Whether the loop is gone round: over a list's items, or the body's own keys
    private static boolean isRounded(final Term item) {
        return Each.isItem(item) || Each.isBodyKey(item);
    }

    // The pass, holding its key where the loop goes over a map's keys
    private Round round(final RunState s, final Each item, final Rounds outside) {
        final Round r = Round.builder()
                .test(s.getNode())
                .call(s.getCalls())
                .head(s.getNode().getLoop())
                .item(item)
                .pass(s.getRounds().passAt(s.getNode(), s.getCalls()))
                .outer(outside.active())
                .build();
        return Each.isKey(item) ? r.toBuilder().held(judge.item(item, outside.round(r)).orElse(null)).build() : r;
    }

    private List<RunState> sides(final RunState s, final boolean into) {
        final LoopHead head = s.getNode().getLoop();
        return s.getNode()
                .getEdges()
                .stream()
                .filter(e -> head.getContinues().equals(e.getWhen()) == into)
                .map(e -> Passed.side(s, e, inCaller).toBuilder().decided(true).build())
                .flatMap(p -> s.through(graph, p).stream())
                .collect(Collectors.toList());
    }

    // Whether the run is still in the loop at the node: in the loop's own call and inside it, or in a call it made
    static boolean stays(final RunState s, final Round r, final Node at) {
        if (r.getCall() == s.getCalls()) {
            return r.getHead().contains(at.getAt());
        }
        for (Link<Return> c = s.getCalls(); c != null; c = c.rest) {
            if (c.rest == r.getCall()) {
                return true;
            }
        }
        return false;
    }
}
