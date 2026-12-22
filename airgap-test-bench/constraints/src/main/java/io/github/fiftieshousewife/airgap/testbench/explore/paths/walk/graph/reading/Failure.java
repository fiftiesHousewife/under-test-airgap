package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.reading;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import lombok.Value;

/** A way a call fails: the condition it fails under, the one it goes on under, and the type of what it throws. */
@Value
public class Failure {
    Condition fails;
    Condition otherwise;
    String thrown;
}
