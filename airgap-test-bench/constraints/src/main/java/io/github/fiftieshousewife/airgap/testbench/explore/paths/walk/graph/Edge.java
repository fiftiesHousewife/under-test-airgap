package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import lombok.Value;

/**
 * One way on from a node: to the node at the instruction given, taken where the condition holds; a node that is no
 * gate has edges with no condition.
 */
@Value
public class Edge {
    Condition when;
    int to;
}
