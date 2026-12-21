package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.Value;

/**
 * A method's gates, calls and outcomes, in the order of their instructions, and the nodes a call of it reaches first.
 */
@Value
public class MethodGraph {
    public static final MethodGraph EMPTY = new MethodGraph(Collections.emptyList(), Collections.emptyList());
    List<Node> nodes;
    List<Integer> entry;

    /** @return the node at the instruction, if one is there */
    public Optional<Node> at(final int instruction) {
        return nodes.stream()
                .filter(n -> n.getAt() == instruction)
                .findFirst();
    }

    /** @return the nodes of the kind */
    public List<Node> of(final NodeKind kind) {
        return nodes.stream()
                .filter(n -> n.getKind() == kind)
                .collect(Collectors.toList());
    }
}
