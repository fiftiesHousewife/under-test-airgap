package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.reading;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Edge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.LambdaRuns;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Node;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.NodeKind;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.LoopHeads;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.LambdaOf;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Param;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

// Each instruction's node: a gate, with the loop it tests if any; a call of the application's methods, or of a lambda,
// made here or passed in to be found by the run; a return or a throw. An optional's orElseThrow or orElseGet given a
// lambda is a gate on whether it is empty, its empty side running the lambda after the method's last instruction,
// then for orElseThrow throwing what the lambda made at the place after that
final class NodeReading {

    private final GraphReading g;
    private final LoopHeads loops;

    NodeReading(final GraphReading g) {
        this.g = g;
        this.loops = new LoopHeads(g.flow, g.side, g.stack);
    }

    Optional<Node.NodeBuilder> node(final int i, final boolean gate) {
        final AbstractInsnNode in = g.flow.method().instructions.get(i);
        final Node.NodeBuilder n = Node.builder()
                .at(i)
                .line(g.line.applyAsInt(i));
        if (gate || isOrElse(i)) {
            return Optional.of(n.kind(NodeKind.GATE).loop(gate ? loops.at(i).orElse(null) : null));
        }
        return in instanceof MethodInsnNode ? call(i, (MethodInsnNode) in, n) : outcome(i, in.getOpcode(), n);
    }

    // The node or, at an optional's orElse, the nodes at the instruction, with their edges and catch blocks
    List<Node> at(final int i, final Node.NodeBuilder n, final Places places) {
        return isOrElse(i) ? orElse(i, n, places.after(i))
                : Collections.singletonList(places.withCatches(n.edges(places.edges(i)).build(), i));
    }

    private boolean isOrElse(final int i) {
        final AbstractInsnNode in = g.flow.method().instructions.get(i);
        return in instanceof MethodInsnNode && LambdaRuns.isOrElse(((MethodInsnNode) in).owner,
                ((MethodInsnNode) in).name) && LambdaRuns.given(actuals(i)).isPresent();
    }

    // The gate at an orElse call, the lambda's call on its empty side and, for orElseThrow, the throw after it
    private List<Node> orElse(final int i, final Node.NodeBuilder gate, final Set<Integer> after) {
        final int size = g.flow.method().instructions.size();
        final MethodInsnNode mi = (MethodInsnNode) g.flow.method().instructions.get(i);
        final boolean throwing = "orElseThrow".equals(mi.name);
        final Map<Integer, Term> actuals = actuals(i);
        final List<Edge> sides = edgesTo(after, LambdaRuns.isEmpty(mi.owner, actuals.get(0), false));
        sides.add(new Edge(LambdaRuns.isEmpty(mi.owner, actuals.get(0), true), size + i));
        final List<Node> out = new ArrayList<>(Arrays.asList(gate.edges(sides).build(), lambdaCall(gate, actuals)
                .at(size + i)
                .edges(throwing ? edgesTo(Collections.singleton(2 * size + i), null) : edgesTo(after, null))
                .build()));
        if (throwing) {
            out.add(thrown(gate, 2 * size + i));
        }
        return out;
    }

    private static Node.NodeBuilder lambdaCall(final Node.NodeBuilder like, final Map<Integer, Term> actuals) {
        final LambdaOf l = LambdaRuns.given(actuals).orElseThrow(IllegalStateException::new);
        return into(like, l, LambdaRuns.actuals(l, Collections.emptyList()));
    }

    private static List<Edge> edgesTo(final Set<Integer> to, final Condition when) {
        return to.stream()
                .map(x -> new Edge(when, x))
                .collect(Collectors.toList());
    }

    private static Node thrown(final Node.NodeBuilder like, final int at) {
        return like.at(at)
                .kind(NodeKind.THROW)
                .targets(Collections.emptyList())
                .actuals(Collections.emptyMap())
                .value(new Unknown("what the lambda made"))
                .edges(Collections.emptyList())
                .build();
    }

    private Optional<Node.NodeBuilder> call(final int i, final MethodInsnNode mi, final Node.NodeBuilder n) {
        final List<MethodRef> ts = g.targets.apply(mi);
        final Map<Integer, Term> actuals = actuals(i);
        if (!ts.isEmpty()) {
            return Optional.of(n.kind(NodeKind.CALL).targets(ts).actuals(actuals));
        }
        return LambdaRuns.mayRunALambda(mi.owner) ? lambdaCall(mi, actuals, n) : Optional.empty();
    }

    // A call of a lambda made here, of one given to a library's method, or of a parameter through an interface, the
    // only way a lambda is called, which the run finds
    private static Optional<Node.NodeBuilder> lambdaCall(final MethodInsnNode mi, final Map<Integer, Term> actuals,
            final Node.NodeBuilder n) {
        final boolean isStatic = mi.getOpcode() == Opcodes.INVOKESTATIC;
        final Term receiver = isStatic ? null : actuals.get(0);
        if (receiver instanceof LambdaOf) {
            final LambdaOf l = (LambdaOf) receiver;
            return Optional.of(into(n, l, LambdaRuns.actuals(l, LambdaRuns.arguments(actuals, false))));
        }
        final Optional<LambdaOf> given = LambdaRuns.given(actuals);
        if (given.isPresent()) {
            return Optional.of(into(n, given.get(), LambdaRuns.actuals(given.get(), Collections.emptyList())));
        }
        return isOfParam(mi, receiver) ? Optional.of(n.kind(NodeKind.CALL).actuals(actuals)) : Optional.empty();
    }

    private static boolean isOfParam(final MethodInsnNode mi, final Term receiver) {
        return mi.getOpcode() == Opcodes.INVOKEINTERFACE && receiver instanceof Param;
    }

    private static Node.NodeBuilder into(final Node.NodeBuilder n, final LambdaOf l, final Map<Integer, Term> as) {
        return n.kind(NodeKind.CALL).targets(Collections.singletonList(LambdaRuns.method(l))).actuals(as);
    }

    private Optional<Node.NodeBuilder> outcome(final int i, final int op, final Node.NodeBuilder n) {
        if (op == Opcodes.ATHROW) {
            return Optional.of(n.kind(NodeKind.THROW).value(g.stack.apply(i, 0)));
        }
        if (op >= Opcodes.IRETURN && op <= Opcodes.ARETURN) {
            return Optional.of(n.kind(NodeKind.RETURN).value(g.stack.apply(i, 0)));
        }
        return op == Opcodes.RETURN ? Optional.of(n.kind(NodeKind.RETURN)) : Optional.empty();
    }

    private Map<Integer, Term> actuals(final int i) {
        final MethodInsnNode mi = (MethodInsnNode) g.flow.method().instructions.get(i);
        return g.actuals.apply(i, mi);
    }
}
