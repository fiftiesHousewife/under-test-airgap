package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.reading;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.EntityColumns;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Edge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.LambdaRuns;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Node;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.NodeKind;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Made;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

// A call that may fail, as a gate for each way it may: its receiver null, where it is a member the body may lack or a
// parameter below the handler; a read of the body as a type it isn't; a saved row breaking its table's constraints. The
// first gate is at the call's place; the failing side of each throws, and the call follows the last. Each is held at
// a place past three times the method's instructions, beyond those of an optional's lambda
final class FailingCalls {

    static final String NULL_POINTER = "java/lang/NullPointerException";

    private final GraphReading g;
    private final Places places;

    FailingCalls(final GraphReading g, final Places places) {
        this.g = g;
        this.places = places;
    }

    // The ways each call may fail, by the call's instruction
    static Map<Integer, List<Failure>> of(final GraphReading g, final List<Integer> live) {
        final Map<Integer, List<Failure>> out = new TreeMap<>();
        live.forEach(i -> {
            final AbstractInsnNode in = g.flow.method().instructions.get(i);
            if (in instanceof MethodInsnNode) {
                final List<Failure> ways = ways(g, i, (MethodInsnNode) in);
                if (!ways.isEmpty()) {
                    out.put(i, ways);
                }
            }
        });
        return out;
    }

    // The gates at the call, the throw on each one's failing side and, where the call is a node, the call
    List<Node> around(final int i, final List<Failure> ways, final Node.NodeBuilder call) {
        final List<Node> out = new ArrayList<>();
        for (int k = 0; k < ways.size(); k++) {
            final Failure f = ways.get(k);
            final List<Edge> sides = new ArrayList<>(Collections.singletonList(new Edge(f.getFails(),
                    place(i, 2 * k + 1))));
            onward(i, k, k + 1 == ways.size() && call == null).forEach(to -> sides.add(new Edge(f.getOtherwise(), to)));
            out.add(Node.builder().at(k == 0 ? i : place(i, 2 * k)).line(g.line.applyAsInt(i)).kind(NodeKind.GATE)
                    .edges(sides).build());
            out.add(places.withCatches(thrown(i, f, place(i, 2 * k + 1)), i));
        }
        if (call != null) {
            out.add(places.withCatches(call.at(place(i, 2 * ways.size())).edges(places.edges(i)).build(), i));
        }
        return out;
    }

    // The next gate's place or the call's; past the last gate of a call that is no node, the nodes after the call
    private List<Integer> onward(final int i, final int k, final boolean last) {
        if (!last) {
            return Collections.singletonList(place(i, 2 * (k + 1)));
        }
        final List<Integer> out = new ArrayList<>();
        places.edges(i).forEach(e -> out.add(e.getTo()));
        return out;
    }

    private int place(final int i, final int slot) {
        return (3 + slot) * g.flow.method().instructions.size() + i;
    }

    private Node thrown(final int i, final Failure f, final int at) {
        return Node.builder()
                .at(at)
                .line(g.line.applyAsInt(i))
                .kind(NodeKind.THROW)
                .value(new Made(f.getThrown(), i))
                .edges(Collections.emptyList())
                .build();
    }

    private static List<Failure> ways(final GraphReading g, final int i, final MethodInsnNode mi) {
        final List<Failure> out = new ArrayList<>();
        if (hasReceiver(mi)) {
            final Term receiver = g.stack.apply(i, Type.getArgumentTypes(mi.desc).length);
            if (g.nullable.test(receiver)) {
                out.add(new Failure(new Condition("==", receiver, new Const(null)),
                        new Condition("!=", receiver, new Const(null)), NULL_POINTER));
            }
        }
        final Failure other = g.failure.apply(i, mi);
        if (other != null) {
            out.add(other);
        }
        final EntityColumns row = g.saved.apply(mi.owner, mi.name);
        if (row != null) {
            out.addAll(SavedRowFailures.of(row, field -> g.fieldOf.apply(i, field)));
        }
        return out;
    }

    private static boolean hasReceiver(final MethodInsnNode mi) {
        return mi.getOpcode() != Opcodes.INVOKESTATIC && !"<init>".equals(mi.name)
                && !LambdaRuns.isOrElse(mi.owner, mi.name);
    }
}
