package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.CallGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.ClassIndex;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.Bounds;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.KeptSummaries;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.MethodSummary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.Walking;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.WalkingStack;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.HandlerGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.MethodGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

// Each method's summary, walked from a root: a handler, or a method the code outside a walk asks for. Each root has its
// call graph, read first, which says which calls are cut, by the two methods alone (see CallGraph), so a summary is
// the same whichever caller reached it first and is kept by its root and method. A call back into a method being
// walked, which the graph's cuts leave only to a call no instruction makes, is cut too, and what calls back is not
// kept. A method with no code is opaque. A field's value is kept where nothing was cut while it was followed
final class Summaries {

    boolean readingPaths = true;
    private final Map<FieldRead, Term> fieldValues = new HashMap<>();
    private final Walker walker;
    private final Map<MethodRef, CallGraph> graphs = new HashMap<>();
    private final KeptSummaries done = new KeptSummaries();
    private final WalkingStack stack = new WalkingStack();
    private Bounds reached = new Bounds();
    private int walks;

    Summaries(final Walker walker) {
        this.walker = walker;
    }

    void clear() {
        done.clear();
        graphs.clear();
        fieldValues.clear();
        reached = new Bounds();
    }

    int analysed() {
        return walks;
    }

    Bounds bounds() {
        return reached;
    }

    Term fieldValue(final FieldRead read, final Supplier<Term> resolve) {
        return reached.keptWhereNoneReached(fieldValues, read, resolve);
    }

    // The handler's graph, each method it reaches read once, for its graph and what it returns and stores alone, by
    // the handler's call graph
    HandlerGraph graph(final MethodRef handler) {
        clear();
        readingPaths = false;
        try {
            return HandlerGraph.ofCalls(handler, (caller, m) -> graphOf(caller == null ? ofRoot(handler, 0)
                    : forGraph(handler, caller, m)));
        } finally {
            readingPaths = true;
        }
    }

    private MethodSummary forGraph(final MethodRef root, final MethodRef caller, final MethodRef method) {
        final CallGraph graph = graphs.get(root);
        return graph.isCut(caller, method) ? MethodSummary.EMPTY : of(graph, method, 1);
    }

    private static MethodGraph graphOf(final MethodSummary s) {
        return s == MethodSummary.EMPTY ? null : s.getGraph();
    }

    MethodSummary read(final MethodRef method) {
        return done.of(method);
    }

    MethodSummary ofRoot(final MethodRef root, final int depth) {
        final CallGraph graph = graphs.computeIfAbsent(root, this::graphOf);
        return of(graph, root, depth);
    }

    // What is read outside a walk is read by the root's call graph, as its path reading was, so its calls are followed
    <T> T byGraphOf(final MethodRef root, final Supplier<T> reading) {
        stack.push(new Walking(root + " read outside a walk", graphs.computeIfAbsent(root, this::graphOf)));
        try {
            return reading.get();
        } finally {
            stack.pop();
        }
    }

    MethodSummary calledFrom(final MethodRef caller, final MethodRef method, final int depth) {
        final CallGraph graph = stack.graph();
        if (graph == null || graph.isCut(caller, method)) {
            reached.reached();
            return MethodSummary.EMPTY;
        }
        return of(graph, method, depth);
    }

    private MethodSummary of(final CallGraph graph, final MethodRef ref, final int depth) {
        final String key = graph.root() + " " + ref + (depth == 0 ? " handler" : "");
        final MethodSummary known = done.get(key);
        if (known != null) {
            return known;
        }
        if (stack.callsBack(key)) {
            reached.reached();
            return MethodSummary.EMPTY;
        }
        return walked(new Walking(key, graph), ref, depth);
    }

    private CallGraph graphOf(final MethodRef root) {
        final int deepest = walker.limits.getCallDepth();
        final CallGraph graph = CallGraph.of(walker.dispatch, root, deepest);
        final String lost = Limits.reached("callDepth", deepest, "its calls not read");
        graph.leftAtDepth().forEach(m -> reached.reached(m, lost));
        return graph;
    }

    private MethodSummary walked(final Walking walking, final MethodRef ref, final int depth) {
        final MethodNode m = walker.method(ref.getOwner(), ref.getName(), ref.getDesc());
        if (ClassIndex.isOpaque(m)) {
            return MethodSummary.EMPTY;
        }
        stack.push(walking);
        walks++;
        try {
            final MethodSummary s = new MethodWalk(walker, new MethodWalk.Walked(ref.getOwner(), m), depth).run();
            if (stack.isWhole(walking)) {
                done.put(walking.getKey(), ref, s);
            }
            return s;
        } catch (AnalyzerException e) {
            return MethodSummary.EMPTY;
        } finally {
            stack.pop();
        }
    }
}
