package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Flow;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.Builder;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LookupSwitchInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;

/**
 * Reads one method's graph from its bytecode, with what the walk of the method already reads: its control flow, the
 * condition each side of a branch is taken under, the values at each instruction and the methods a call may run. A
 * branch whose other side the constants rule out is no gate: the way through it goes on to the side left.
 */
@Builder
public final class GraphReading {

    private final Flow flow;
    private final BiFunction<Integer, Integer, Condition> side;
    private final Predicate<Condition> never;
    private final IntFunction<Term> top;
    private final BiFunction<Integer, MethodInsnNode, Map<Integer, Term>> actuals;
    private final Function<MethodInsnNode, List<MethodRef>> targets;
    private final IntUnaryOperator line;

    /** @return the method's graph */
    public MethodGraph read() {
        final Map<Integer, List<Integer>> open = openSides();
        final Map<Integer, Node.NodeBuilder> nodes = new TreeMap<>();
        live().forEach(i -> node(i, open).ifPresent(n -> nodes.put(i, n)));
        return new MethodGraph(nodes.entrySet()
                .stream()
                .map(e -> e.getValue().edges(edges(e.getKey(), open, nodes.keySet())).build())
                .collect(Collectors.toList()), new ArrayList<>(reached(0, open, nodes.keySet())));
    }

    private List<Integer> live() {
        final List<Integer> out = new ArrayList<>();
        for (int i = 0; i < flow.method().instructions.size(); i++) {
            if (flow.isLive(i)) {
                out.add(i);
            }
        }
        return out;
    }

    // Each branch's sides the constants leave open, by the branch's instruction
    private Map<Integer, List<Integer>> openSides() {
        final Map<Integer, List<Integer>> out = new TreeMap<>();
        live().stream()
                .filter(i -> isBranch(insn(i)))
                .forEach(i -> out.put(i, flow.successors(i)
                        .stream()
                        .filter(s -> !never.test(side.apply(i, s)))
                        .collect(Collectors.toList())));
        return out;
    }

    private Optional<Node.NodeBuilder> node(final int i, final Map<Integer, List<Integer>> open) {
        final AbstractInsnNode in = insn(i);
        final Node.NodeBuilder n = Node.builder()
                .at(i)
                .line(line.applyAsInt(i))
                .targets(Collections.emptyList())
                .actuals(Collections.emptyMap());
        if (open.containsKey(i)) {
            return open.get(i).size() > 1 ? Optional.of(n.kind(NodeKind.GATE)) : Optional.empty();
        }
        return in instanceof MethodInsnNode ? call(i, (MethodInsnNode) in, n) : outcome(i, in.getOpcode(), n);
    }

    private Optional<Node.NodeBuilder> call(final int i, final MethodInsnNode mi, final Node.NodeBuilder n) {
        final List<MethodRef> ts = targets.apply(mi);
        return ts.isEmpty() ? Optional.empty()
                : Optional.of(n.kind(NodeKind.CALL).targets(ts).actuals(actuals.apply(i, mi)));
    }

    private Optional<Node.NodeBuilder> outcome(final int i, final int op, final Node.NodeBuilder n) {
        if (op == Opcodes.ATHROW) {
            return Optional.of(n.kind(NodeKind.THROW).value(top.apply(i)));
        }
        if (op >= Opcodes.IRETURN && op <= Opcodes.ARETURN) {
            return Optional.of(n.kind(NodeKind.RETURN).value(top.apply(i)));
        }
        return op == Opcodes.RETURN ? Optional.of(n.kind(NodeKind.RETURN)) : Optional.empty();
    }

    private List<Edge> edges(final int i, final Map<Integer, List<Integer>> open, final Set<Integer> nodes) {
        final boolean gate = open.containsKey(i);
        final List<Edge> out = new ArrayList<>();
        (gate ? open.get(i) : new ArrayList<>(flow.successors(i))).forEach(s -> reached(s, open, nodes)
                .forEach(to -> out.add(new Edge(gate ? side.apply(i, s) : null, to))));
        return out;
    }

    // The nodes the instruction leads to, through instructions that are no node and branches the constants decide
    private Set<Integer> reached(final int from, final Map<Integer, List<Integer>> open, final Set<Integer> nodes) {
        final Set<Integer> out = new TreeSet<>();
        final Set<Integer> seen = new HashSet<>();
        final Deque<Integer> todo = new ArrayDeque<>(Collections.singleton(from));
        while (!todo.isEmpty()) {
            final int i = todo.pop();
            if (nodes.contains(i)) {
                out.add(i);
            } else if (seen.add(i)) {
                todo.addAll(next(i, open));
            }
        }
        return out;
    }

    private Collection<Integer> next(final int i, final Map<Integer, List<Integer>> open) {
        return open.containsKey(i) ? open.get(i) : flow.successors(i);
    }

    private AbstractInsnNode insn(final int i) {
        return flow.method().instructions.get(i);
    }

    private static boolean isBranch(final AbstractInsnNode in) {
        return isConditionalJump(in) || in instanceof TableSwitchInsnNode || in instanceof LookupSwitchInsnNode;
    }

    private static boolean isConditionalJump(final AbstractInsnNode in) {
        return in instanceof JumpInsnNode && in.getOpcode() != Opcodes.GOTO && in.getOpcode() != Opcodes.JSR;
    }
}
