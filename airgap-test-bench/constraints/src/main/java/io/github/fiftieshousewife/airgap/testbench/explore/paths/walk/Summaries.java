package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.CallGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.ClassIndex;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.Bounds;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.KeptSummaries;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.MethodSummary;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.FieldRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.AnalyzerException;

// Each method's summary, walked from a root: a handler, or a method the code outside a walk asks for. Each root has its
// call graph, read first, which says which calls are cut, by the two methods alone (see CallGraph), so a summary is
// the same whichever caller reached it first and is kept by its root and method. A call back into a method being
// walked, which the graph's cuts leave only to a call no instruction makes, is cut too, and what calls back is not
// kept. A method with no code is opaque. A field's value is kept where nothing was cut while it was followed
final class Summaries {

    private final Map<FieldRead, Term> fieldValues = new HashMap<>();
    private final Walker walker;
    private final Map<MethodRef, CallGraph> graphs = new HashMap<>();
    private final KeptSummaries done = new KeptSummaries();
    private final List<Walking> stack = new ArrayList<>();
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

    MethodSummary read(final MethodRef method) {
        return done.of(method);
    }

    MethodSummary ofRoot(final MethodRef root, final int depth) {
        final CallGraph graph = graphs.computeIfAbsent(root, this::graphOf);
        return of(graph, root, depth);
    }

    MethodSummary calledFrom(final MethodRef caller, final MethodRef method, final int depth) {
        final CallGraph graph = stack.isEmpty() ? null : stack.get(stack.size() - 1).graph;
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
        return callsBack(key) ? MethodSummary.EMPTY : walked(new Walking(key, graph), ref, depth);
    }

    private CallGraph graphOf(final MethodRef root) {
        final int deepest = walker.limits.getCallDepth();
        final CallGraph graph = CallGraph.of(walker.dispatch, root, deepest);
        final String lost = Limits.reached("callDepth", deepest, "its calls not read");
        graph.leftAtDepth().forEach(m -> reached.reached(m, lost));
        return graph;
    }

    private boolean callsBack(final String key) {
        final int caller = IntStream.range(0, stack.size())
                .filter(i -> stack.get(i).key.equals(key))
                .findFirst()
                .orElse(-1);
        if (caller < 0) {
            return false;
        }
        reached.reached();
        final Walking top = stack.get(stack.size() - 1);
        top.callsBackTo = Math.min(top.callsBackTo, caller);
        return true;
    }

    private MethodSummary walked(final Walking walking, final MethodRef ref, final int depth) {
        final MethodNode m = walker.method(ref.getOwner(), ref.getName(), ref.getDesc());
        if (ClassIndex.isOpaque(m)) {
            return MethodSummary.EMPTY;
        }
        stack.add(walking);
        walks++;
        try {
            final MethodSummary s = new MethodWalk(walker, new MethodWalk.Walked(ref.getOwner(), m), depth).run();
            if (walking.callsBackTo >= stack.size() - 1) {
                done.put(walking.key, ref, s);
            }
            return s;
        } catch (AnalyzerException e) {
            return MethodSummary.EMPTY;
        } finally {
            stack.remove(stack.size() - 1);
            passUp(walking);
        }
    }

    private void passUp(final Walking walking) {
        if (!stack.isEmpty()) {
            final Walking caller = stack.get(stack.size() - 1);
            caller.callsBackTo = Math.min(caller.callsBackTo, walking.callsBackTo);
        }
    }

    // A method being walked, the root's call graph it is walked by, and the shallowest caller it calls back into
    private static final class Walking {
        final String key;
        final CallGraph graph;
        int callsBackTo = Integer.MAX_VALUE;

        Walking(final String key, final CallGraph graph) {
            this.key = key;
            this.graph = graph;
        }
    }
}
