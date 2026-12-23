package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Edge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.InCaller;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Node;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import lombok.Value;

/**
 * A gate a run passed: where it is, the edge taken, that edge's condition in the handler's terms, whether the body
 * decided it or the run chose it, the call of its method it was passed in, which two calls of the method don't
 * share, the call that led into its method, null in the handler, and the loops' passes it was passed in.
 */
@Value
@Builder(toBuilder = true)
public class Passed {
    MethodRef method;
    Node gate;
    Edge taken;
    Condition inHandler;
    boolean decided;
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    Object call;
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    CalledFrom calledFrom;
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    Object round;

    static Passed side(final RunState s, final Edge e, final InCaller inCaller) {
        return builder().method(s.getMethod())
                .gate(s.getNode())
                .taken(e)
                .inHandler(s.inHandler(e.getWhen(), inCaller))
                .call(s.getCalls())
                .calledFrom(s.getCalls() == null ? null
                        : new CalledFrom(s.getCalls().head.getCaller(), s.getCalls().head.getCall().getAt()))
                .round(s.getRounds())
                .build();
    }
}
