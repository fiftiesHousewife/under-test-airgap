package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Each;
import java.util.Optional;

/** What a run asks of the body, in the loops it is in: whether a condition holds, and how many items a loop has. */
public interface RoundJudge {

    /** @return TRUE, FALSE, or anything else where it is undecided */
    Object holds(Condition c, Rounds rounds);

    /** @return the number of items, a list's or a map's keys, or anything else where it is undecided */
    default Object items(final Each loop, final Rounds rounds) {
        return loop;
    }

    /** @return the item a loop holds in the rounds given, its own pass among them; none where it is undecided */
    default Optional<Object> item(final Each loop, final Rounds rounds) {
        return Optional.empty();
    }
}
