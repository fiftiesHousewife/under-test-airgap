package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.LoopHead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Made;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Value;

/**
 * A node of a method's graph, at its instruction: a gate, whose edges each hold the condition they are taken under; a
 * call of the application's methods, with its arguments by the callee's parameter slots, the receiver at 0; or an
 * outcome, a return or a throw, with what it returns or throws. Its operands are in the method's own terms. A call or
 * a throw inside a try holds the catch blocks around it, the innermost first. A
 * gate that is a loop's test over a list's items holds the loop.
 */
@Value
@Builder(toBuilder = true)
public class Node {
    int at;
    int line;
    NodeKind kind;
    Term value;
    @Builder.Default
    List<MethodRef> targets = Collections.emptyList();
    @Builder.Default
    Map<Integer, Term> actuals = Collections.emptyMap();
    List<Edge> edges;
    @Builder.Default
    List<Catch> catches = Collections.emptyList();
    LoopHead loop;

    /** @return the type of the exception a throw throws, read as its constructor's call on what was made */
    public String thrownType() {
        final Term v = value instanceof CallTo ? ((CallTo) value).getReceiver() : value;
        return v instanceof Made ? ((Made) v).getType() : String.valueOf(value);
    }
}
