package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.reading;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.entities.EntityColumns;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Flow;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.MethodGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Node;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.BiFunction;
import java.util.function.Function;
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

    final Flow flow;
    final BiFunction<Integer, Integer, Condition> side;
    final Predicate<Condition> never;
    final BiFunction<Integer, Integer, Term> stack;
    final BiFunction<Integer, MethodInsnNode, Map<Integer, Term>> actuals;
    final Function<MethodInsnNode, List<MethodRef>> targets;
    final IntUnaryOperator line;
    final Predicate<Term> nullable;
    final BiFunction<Integer, MethodInsnNode, Failure> failure;
    final BiFunction<String, String, EntityColumns> saved;
    final BiFunction<Integer, String, Term> fieldOf;

    /** @return the method's graph */
    public MethodGraph read() {
        final Map<Integer, List<Integer>> open = openSides();
        final NodeReading reading = new NodeReading(this);
        final Map<Integer, Node.NodeBuilder> nodes = new TreeMap<>();
        live().forEach(i -> reading.node(i, open.containsKey(i) && open.get(i).size() > 1)
                .ifPresent(n -> nodes.put(i, n)));
        final Map<Integer, List<Failure>> failing = FailingCalls.of(this, live());
        final Set<Integer> places = new TreeSet<>(nodes.keySet());
        places.addAll(failing.keySet());
        final Places at = new Places(this, open, places);
        final FailingCalls calls = new FailingCalls(this, at);
        final List<Node> out = new ArrayList<>();
        places.forEach(i -> out.addAll(failing.containsKey(i) ? calls.around(i, failing.get(i), nodes.get(i))
                : reading.at(i, nodes.get(i), at)));
        return new MethodGraph(out, new ArrayList<>(at.reached(0)));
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
