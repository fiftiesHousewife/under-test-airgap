package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import lombok.Value;

/** The call a run went into a method by: the method that made it, and the call's instruction in it. */
@Value
public class CalledFrom {
    MethodRef caller;
    int at;
}
