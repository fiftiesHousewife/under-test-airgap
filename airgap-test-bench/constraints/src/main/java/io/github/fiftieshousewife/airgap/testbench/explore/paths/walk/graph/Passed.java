package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import lombok.Builder;
import lombok.Value;

/**
 * A gate a run passed: where it is, the edge taken, that edge's condition in the handler's terms, and whether the
 * body decided it or the run chose it.
 */
@Value
@Builder(toBuilder = true)
public class Passed {
    MethodRef method;
    Node gate;
    Edge taken;
    Condition inHandler;
    boolean decided;
}
