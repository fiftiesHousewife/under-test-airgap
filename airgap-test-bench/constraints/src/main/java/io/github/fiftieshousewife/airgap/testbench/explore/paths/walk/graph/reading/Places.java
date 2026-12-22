package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.reading;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.exceptions.CatchBlocks;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Catch;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Edge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Node;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.NodeKind;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.objectweb.asm.tree.MethodNode;

// Where each instruction of a method leads in its graph: the nodes it reaches through instructions that are no node
// and branches the constants decide, each node's edges, and the catch blocks around it
final class Places {

    private final GraphReading g;
    private final Map<Integer, List<Integer>> open;
    private final Set<Integer> nodes;

    Places(final GraphReading g, final Map<Integer, List<Integer>> open, final Set<Integer> nodes) {
        this.g = g;
        this.open = open;
        this.nodes = nodes;
    }

    Set<Integer> after(final int i) {
        final Set<Integer> out = new TreeSet<>();
        g.flow.successors(i).forEach(s -> out.addAll(reached(s)));
        return out;
    }

    List<Edge> edges(final int i) {
        final boolean gate = open.containsKey(i);
        final List<Edge> out = new ArrayList<>();
        (gate ? open.get(i) : new ArrayList<>(g.flow.successors(i))).forEach(s -> reached(s)
                .forEach(to -> out.add(new Edge(gate ? g.side.apply(i, s) : null, to))));
        return out;
    }

    // The nodes the instruction leads to, through instructions that are no node and branches the constants decide
    Set<Integer> reached(final int from) {
        final Set<Integer> out = new TreeSet<>();
        final Set<Integer> seen = new HashSet<>();
        final Deque<Integer> todo = new ArrayDeque<>(Collections.singleton(from));
        while (!todo.isEmpty()) {
            final int i = todo.pop();
            if (nodes.contains(i)) {
                out.add(i);
            } else if (seen.add(i)) {
                todo.addAll(next(i));
            }
        }
        return out;
    }

    // A call's or a throw's catch blocks around its instruction, the innermost first, each going on to the nodes its
    // handler reaches
    Node withCatches(final Node n, final int instruction) {
        if (n.getKind() != NodeKind.CALL && n.getKind() != NodeKind.THROW) {
            return n;
        }
        final MethodNode m = g.flow.method();
        final List<Catch> out = new ArrayList<>();
        m.tryCatchBlocks.stream()
                .filter(t -> CatchBlocks.covers(m, t, instruction))
                .forEach(t -> reached(m.instructions.indexOf(t.handler)).forEach(to -> out.add(new Catch(t.type, to))));
        return out.isEmpty() ? n : n.toBuilder().catches(out).build();
    }

    private Collection<Integer> next(final int i) {
        return open.containsKey(i) ? open.get(i) : g.flow.successors(i);
    }
}
