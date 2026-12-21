package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import lombok.Value;

/** One call on the way from the handler to a method: the method that made it and the call's node there. */
@Value
public class CallStep {
    MethodRef caller;
    Node call;
}
