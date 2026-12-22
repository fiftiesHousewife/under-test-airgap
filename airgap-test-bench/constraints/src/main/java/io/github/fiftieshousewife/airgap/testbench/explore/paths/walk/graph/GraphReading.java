package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Flow;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions.CatchBlocks;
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
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;

/**
 * Reads one method's graph from its bytecode, with what the walk of the method already reads: its control flow, the
 * condition each side of a branch is taken under, the values at each instruction and the methods a call may run. A
 * branch whose other side the constants rule out is no gate: the way through it goes on to the side left.
 */
@Builder
public final class GraphReading {

    final Flow flow;
    final BiFunction<Integer, Integer, Condition> side;
    final Predicate<Condition> never;
    final IntFunction<Term> top;
    final BiFunction<Integer, MethodInsnNode, Map<Integer, Term>> actuals;
    final Function<MethodInsnNode, List<MethodRef>> targets;
    final IntUnaryOperator line;

    /** @return the method's graph */
    public MethodGraph read() {
        final Map<Integer, List<Integer>> open = openSides();
        final NodeReading reading = new NodeReading(this);
        final Map<Integer, Node.NodeBuilder> nodes = new TreeMap<>();
        live().forEach(i -> reading.node(i, open.containsKey(i) && open.get(i).size() > 1)
                .ifPresent(n -> nodes.put(i, n)));
        final List<Node> out = new ArrayList<>();
        nodes.forEach((i, n) -> out.addAll(reading.isOrElse(i)
                ? reading.orElse(i, n, after(i, open, nodes.keySet()))
                : Collections.singletonList(withCatches(n.edges(edges(i, open, nodes.keySet())).build(), open,
                        nodes.keySet()))));
        return new MethodGraph(out, new ArrayList<>(reached(0, open, nodes.keySet())));
    }

    // A call's or a throw's catch blocks, the innermost first, each going on to the nodes its handler reaches
    private Node withCatches(final Node n, final Map<Integer, List<Integer>> open, final Set<Integer> nodes) {
        if (n.getKind() != NodeKind.CALL && n.getKind() != NodeKind.THROW) {
            return n;
        }
        final MethodNode m = flow.method();
        final List<Catch> out = new ArrayList<>();
        m.tryCatchBlocks.stream()
                .filter(t -> CatchBlocks.covers(m, t, n.getAt()))
                .forEach(t -> reached(m.instructions.indexOf(t.handler), open, nodes)
                        .forEach(to -> out.add(new Catch(t.type, to))));
        return out.isEmpty() ? n : n.toBuilder().catches(out).build();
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

    private Set<Integer> after(final int i, final Map<Integer, List<Integer>> open, final Set<Integer> nodes) {
        final Set<Integer> out = new TreeSet<>();
        flow.successors(i).forEach(s -> out.addAll(reached(s, open, nodes)));
        return out;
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
