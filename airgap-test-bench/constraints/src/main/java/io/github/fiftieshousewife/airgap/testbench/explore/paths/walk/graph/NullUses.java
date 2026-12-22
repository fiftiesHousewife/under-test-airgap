package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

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

// A call on a value that may be null, a member the body may lack or a parameter below the handler, as a gate on
// whether it is: on the null side a throw of a null pointer exception, held at a place after twice the method's
// instructions, past the places of an optional's lambda; on the other side the call, held at the place after that
final class NullUses {

    static final String NULL_POINTER = "java/lang/NullPointerException";

    private final GraphReading g;
    private final Places places;

    NullUses(final GraphReading g, final Places places) {
        this.g = g;
        this.places = places;
    }

    // The receiver of each call on a value that may be null, by the call's instruction
    static Map<Integer, Term> of(final GraphReading g, final List<Integer> live) {
        final Map<Integer, Term> out = new TreeMap<>();
        live.forEach(i -> {
            final AbstractInsnNode in = g.flow.method().instructions.get(i);
            if (in instanceof MethodInsnNode && hasReceiver((MethodInsnNode) in)) {
                final Term receiver = g.stack.apply(i, Type.getArgumentTypes(((MethodInsnNode) in).desc).length);
                if (g.nullable.test(receiver)) {
                    out.put(i, receiver);
                }
            }
        });
        return out;
    }

    // The gate at the call's place, the throw on its null side and, where the call is a node, the call
    List<Node> around(final int i, final Term receiver, final Node.NodeBuilder call) {
        final int size = g.flow.method().instructions.size();
        final Condition present = new Condition("!=", receiver, new Const(null));
        final List<Edge> sides = new ArrayList<>(Collections.singletonList(
                new Edge(new Condition("==", receiver, new Const(null)), 3 * size + i)));
        final List<Node> out = new ArrayList<>();
        if (call == null) {
            places.edges(i).forEach(e -> sides.add(new Edge(present, e.getTo())));
        } else {
            sides.add(new Edge(present, 4 * size + i));
            out.add(places.withCatches(call.at(4 * size + i).edges(places.edges(i)).build(), i));
        }
        out.add(0, Node.builder().at(i).line(g.line.applyAsInt(i)).kind(NodeKind.GATE).edges(sides).build());
        out.add(places.withCatches(thrown(i, 3 * size + i), i));
        return out;
    }

    private Node thrown(final int i, final int at) {
        return Node.builder()
                .at(at)
                .line(g.line.applyAsInt(i))
                .kind(NodeKind.THROW)
                .value(new Made(NULL_POINTER, i))
                .edges(Collections.emptyList())
                .build();
    }

    private static boolean hasReceiver(final MethodInsnNode mi) {
        return mi.getOpcode() != Opcodes.INVOKESTATIC && !"<init>".equals(mi.name)
                && !LambdaRuns.isOrElse(mi.owner, mi.name);
    }
}
