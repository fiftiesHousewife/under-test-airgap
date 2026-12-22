package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * The ways out of a handler's methods each node can reach: a return, or the type of an exception thrown out of the
 * method, a called method's thrown out of the call. Worked out over every method until none changes, so a method is
 * read once however many call it. An exception a catch block around the throw or the call catches goes on from the
 * block, and isn't thrown out.
 */
public final class Exits {

    public static final String RETURNS = "return";
    private static final int MOST_ROUNDS = 100;
    private static final Function<MethodRef, Map<Integer, Set<String>>> FRESH = ignored -> new HashMap<>();
    private static final Function<Integer, Set<String>> NONE = ignored -> new TreeSet<>();

    private final HandlerGraph graph;
    private final BiPredicate<String, String> catches;
    private final Map<MethodRef, Map<Integer, Set<String>>> byNode = new HashMap<>();

    private Exits(final HandlerGraph graph, final BiPredicate<String, String> catches) {
        this.graph = graph;
        this.catches = catches;
    }

    /**
     * @param catches whether a catch block for the first type, null for all, catches the second
     * @return the ways out each node of the handler's methods can reach
     */
    public static Exits of(final HandlerGraph graph, final BiPredicate<String, String> catches) {
        final Exits out = new Exits(graph, catches);
        boolean changed = true;
        for (int round = 0; changed && round < MOST_ROUNDS; round++) {
            changed = graph.methods()
                    .stream()
                    .map(out::readOnce)
                    .reduce(false, Boolean::logicalOr);
        }
        return out;
    }

    /** @return the ways out the node at the instruction can reach */
    public Set<String> from(final MethodRef m, final int at) {
        return byNode.getOrDefault(m, Collections.emptyMap()).getOrDefault(at, Collections.emptySet());
    }

    /** @return the ways out a call of the method can reach */
    public Set<String> ofMethod(final MethodRef m) {
        final Set<String> out = new TreeSet<>();
        graph.graph(m).getEntry().forEach(at -> out.addAll(from(m, at)));
        return out;
    }

    /** @return whether every way on from the edge throws */
    public boolean onlyThrows(final MethodRef m, final Edge e) {
        final Set<String> reached = from(m, e.getTo());
        return !reached.isEmpty() && !reached.contains(RETURNS);
    }

    // Each node's ways out from those after it, the last nodes first, until a pass changes none
    private boolean readOnce(final MethodRef m) {
        final Map<Integer, Set<String>> mine = byNode.computeIfAbsent(m, FRESH);
        final List<Node> nodes = graph.graph(m).getNodes();
        boolean changed = false;
        boolean again = true;
        while (again) {
            again = false;
            for (int k = nodes.size() - 1; k >= 0; k--) {
                again |= mine.computeIfAbsent(nodes.get(k).getAt(), NONE).addAll(reached(m, nodes.get(k)));
            }
            changed |= again;
        }
        return changed;
    }

    private Set<String> reached(final MethodRef m, final Node n) {
        final Set<String> out = new TreeSet<>();
        if (n.getKind() == NodeKind.RETURN) {
            out.add(RETURNS);
        } else if (n.getKind() == NodeKind.THROW) {
            out.addAll(thrown(m, n, n.thrownType()));
        } else {
            out.addAll(after(m, n));
        }
        return out;
    }

    // A call's ways out are its methods' exceptions, and the nodes after it where any of its methods can return, as a
    // lambda's call the run finds later may
    private Set<String> after(final MethodRef m, final Node n) {
        final Set<String> out = new TreeSet<>();
        final boolean returns = n.getKind() == NodeKind.GATE || n.getTargets().isEmpty() || n.getTargets()
                .stream()
                .anyMatch(t -> !graph.methods().contains(t) || ofMethod(t).contains(RETURNS));
        n.getTargets().forEach(t -> ofMethod(t).stream()
                .filter(x -> !RETURNS.equals(x))
                .forEach(x -> out.addAll(thrown(m, n, x))));
        if (returns) {
            n.getEdges().forEach(e -> out.addAll(from(m, e.getTo())));
        }
        return out;
    }

    // The type thrown out of the node, or where the catch block that catches it goes on to
    private Set<String> thrown(final MethodRef m, final Node n, final String type) {
        return Catch.taking(n, type, catches)
                .map(c -> from(m, c.getTo()))
                .orElse(Collections.singleton(type));
    }
}
