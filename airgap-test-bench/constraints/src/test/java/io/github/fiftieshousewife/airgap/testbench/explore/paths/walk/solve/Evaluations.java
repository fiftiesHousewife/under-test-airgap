package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import java.util.function.Predicate;

/** The solver's view of a body, for the tests of what the solve reports from it. */
public final class Evaluations {

    private Evaluations() {
    }

    /**
     * @param body the body, as JSON
     * @return whether the solver, given the body, finds that a condition may hold
     */
    public static Predicate<Condition> mayHold(final String body) {
        final Solve session = Sessions.on(body);
        return c -> !Boolean.FALSE.equals(session.evaluating.eval(c));
    }
}
