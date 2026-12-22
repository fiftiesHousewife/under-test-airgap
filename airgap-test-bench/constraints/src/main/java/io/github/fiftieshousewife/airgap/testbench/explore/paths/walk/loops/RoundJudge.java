package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.function.Function;

/** What a run asks of the body: whether a condition holds and how many items a list has, in the loops it is in. */
public interface RoundJudge {

    /** @return TRUE, FALSE, or anything else where it is undecided */
    Object holds(Condition c, Rounds rounds);

    /** @return the number of items, or anything else where it is undecided */
    default Object items(final Term list, final Rounds rounds) {
        return list;
    }

    /** @return a judge of conditions alone, which leaves the number of each list's items undecided */
    static RoundJudge of(final Function<Condition, Object> holds) {
        return (c, ignoredRounds) -> holds.apply(c);
    }
}
