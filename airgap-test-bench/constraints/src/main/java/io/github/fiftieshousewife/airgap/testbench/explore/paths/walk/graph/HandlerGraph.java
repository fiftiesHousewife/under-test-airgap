package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * The graphs of the methods a handler reaches through the calls in them, each method's once, and for each method the
 * first call found on the way to it from the handler, the fewest calls deep.
 */
public final class HandlerGraph {

    private final MethodRef root;
    private final Map<MethodRef, MethodGraph> graphs = new LinkedHashMap<>();
    private final Map<MethodRef, CallStep> reachedBy = new LinkedHashMap<>();

    private HandlerGraph(final MethodRef handler) {
        this.root = handler;
    }

    /**
     * @param graphOf each method's graph, or null for a method with none, such as one path reading didn't walk
     * @return the handler's graph and each method's it reaches
     */
    public static HandlerGraph of(final MethodRef handler, final Function<MethodRef, MethodGraph> graphOf) {
        return ofCalls(handler, (ignored, m) -> graphOf.apply(m));
    }

    /**
     * @param graphOf each method's graph, given the method whose call reached it first, null for the handler; or null
     *     for a method with none
     * @return the handler's graph and each method's it reaches
     */
    public static HandlerGraph ofCalls(final MethodRef handler,
            final BiFunction<MethodRef, MethodRef, MethodGraph> graphOf) {
        final HandlerGraph out = new HandlerGraph(handler);
        final Deque<MethodRef> todo = new ArrayDeque<>(Collections.singleton(handler));
        while (!todo.isEmpty()) {
            final MethodRef m = todo.poll();
            final CallStep by = out.reachedBy.get(m);
            final MethodGraph g = graphOf.apply(by == null ? null : by.getCaller(), m);
            if (g != null && out.graphs.putIfAbsent(m, g) == null) {
                g.of(NodeKind.CALL).forEach(c -> out.follow(m, c, todo));
            }
        }
        return out;
    }

    // The methods the call runs, and a lambda it passes on, which the method it calls may run
    private void follow(final MethodRef caller, final Node call, final Deque<MethodRef> todo) {
        Stream.concat(call.getTargets().stream(), LambdaRuns.given(call.getActuals())
                        .map(LambdaRuns::method)
                        .map(Stream::of)
                        .orElseGet(Stream::empty))
                .filter(t -> !t.equals(root) && !reachedBy.containsKey(t))
                .forEach(t -> {
                    reachedBy.put(t, new CallStep(caller, call));
                    todo.add(t);
                });
    }

    public MethodRef handler() {
        return root;
    }

    /** @return each method reached, the handler first */
    public Set<MethodRef> methods() {
        return graphs.keySet();
    }

    /** @return the method's graph, or the empty graph for one not reached */
    public MethodGraph graph(final MethodRef m) {
        return graphs.getOrDefault(m, MethodGraph.EMPTY);
    }

    /** @return the calls from the handler to the method, the handler's first; none for the handler */
    public List<CallStep> chainTo(final MethodRef m) {
        final List<CallStep> out = new ArrayList<>();
        for (MethodRef at = m; reachedBy.containsKey(at); at = reachedBy.get(at).getCaller()) {
            out.add(0, reachedBy.get(at));
        }
        return out;
    }
}
