package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.List;
import lombok.Builder;
import lombok.Value;

/**
 * A node of a method's graph, at its instruction: a gate, whose edges each hold the condition they are taken under; a
 * call of the application's methods, with its arguments; or an outcome, a return or a throw, with what it returns or
 * throws. Its operands are in the method's own terms.
 */
@Value
@Builder
public class Node {
    int at;
    int line;
    NodeKind kind;
    Term value;
    List<MethodRef> targets;
    List<Term> arguments;
    List<Edge> edges;
}
