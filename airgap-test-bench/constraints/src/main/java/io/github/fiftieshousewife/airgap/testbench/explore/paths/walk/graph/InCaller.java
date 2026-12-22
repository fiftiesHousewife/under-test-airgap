package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Map;

/**
 * Puts what a called method reads into its caller's terms, the call's arguments in place of its parameters. Each
 * method takes the call's arguments by the callee's parameter slots, the receiver at 0.
 */
public interface InCaller {

    /** @return the condition in the caller's terms */
    Condition inCaller(MethodRef caller, Map<Integer, Term> actuals, Condition c);

    /** @return the term in the caller's terms */
    Term termInCaller(MethodRef caller, Map<Integer, Term> actuals, Term t);
}
