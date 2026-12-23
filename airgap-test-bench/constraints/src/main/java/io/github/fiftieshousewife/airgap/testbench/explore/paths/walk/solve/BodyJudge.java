package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.RoundJudge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.Rounds;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;

// The solve's judge of one body for a run: a condition judged, and a loop's items counted and held, where the
// condition, as it is set to be judged, needs nothing the solve can't see; the body's own keys are always seen. A
// condition left unjudged is given back, a list left uncounted is its loop
final class BodyJudge implements RoundJudge {

    private final Solve solve;
    private final Map<String, Object> body;
    private final UnaryOperator<Condition> judgeable;

    // judgeable: the condition as it is to be judged, or null where the solve can't judge it
    BodyJudge(final Solve solve, final Map<String, Object> body, final UnaryOperator<Condition> judgeable) {
        this.solve = solve;
        this.body = body;
        this.judgeable = judgeable;
    }

    @Override
    public Object holds(final Condition c, final Rounds rounds) {
        final Condition set = judgeable.apply(c);
        return set == null ? c : solve.evaluating.judgedOn(body, set, rounds);
    }

    @Override
    public Object items(final Each loop, final Rounds rounds) {
        return isCounted(loop) ? solve.evaluating.counted(body, loop, rounds) : loop;
    }

    @Override
    public Optional<Object> item(final Each loop, final Rounds rounds) {
        return isCounted(loop) ? solve.evaluating.heldBy(body, loop, rounds) : Optional.empty();
    }

    private boolean isCounted(final Each loop) {
        return Each.isBodyKey(loop) || judgeable.apply(new Condition("==", loop.getOf(), new Const(null))) != null;
    }
}
