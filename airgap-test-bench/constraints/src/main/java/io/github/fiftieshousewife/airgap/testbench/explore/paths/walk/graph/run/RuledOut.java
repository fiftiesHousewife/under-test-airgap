package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.RoundJudge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.Rounds;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import java.util.Optional;
import java.util.Set;

// The judge of the body a route search starts from, with each condition ruled out failing and the others on the body
// left open, so a route may take either side; each loop goes round as many times as the start has items
final class RuledOut implements RoundJudge {

    private final RoundJudge onStart;
    private final Set<Condition> out;

    RuledOut(final RoundJudge onStart, final Set<Condition> out) {
        this.onStart = onStart;
        this.out = out;
    }

    @Override
    public Object holds(final Condition c, final Rounds rounds) {
        if (out.contains(c)) {
            return Boolean.FALSE;
        }
        return RouteConditions.onBody(c) && !RouteConditions.isLoop(c) ? c : onStart.holds(c, rounds);
    }

    @Override
    public Object items(final Each loop, final Rounds rounds) {
        return onStart.items(loop, rounds);
    }

    @Override
    public Optional<Object> item(final Each loop, final Rounds rounds) {
        return onStart.item(loop, rounds);
    }
}
