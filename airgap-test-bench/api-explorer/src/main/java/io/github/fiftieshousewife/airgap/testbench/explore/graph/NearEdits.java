package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.NodeKind;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Passed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.GraphSolve;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Contradictions;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// The edits the gates on the body nearest a throw offer: on the route a run on the body takes to the frame the agent
// kept the throw at, toward its exception's type, the last gates whose condition reads the body, each edit one that
// may make the condition's negation hold, so the request leaves the route there, the nearest gate's first
final class NearEdits implements GraphLoop.Edits {

    private static final int MOST_GATES = 3;
    private final GraphSolve solve;
    private final RequestEvidence evidence;

    NearEdits(final GraphSolve solve, final RequestEvidence evidence) {
        this.solve = solve;
        this.evidence = evidence;
    }

    @Override
    public List<Map.Entry<String, Map<String, Object>>> of(final Map<String, Object> body, final Fault fault) {
        final List<Map.Entry<String, Map<String, Object>>> edits = new ArrayList<>();
        evidence.run(body)
                .toward(fault.getException().replace('.', '/'))
                .build()
                .first(r -> isThrowAt(r, fault.getAt()))
                .ifPresent(route -> nearest(route).forEach(c -> solve.edits(body, Contradictions.negated(c))
                        .entrySet()
                        .stream()
                        .filter(e -> !Boolean.TRUE.equals(solve.judged(e.getValue(), c)))
                        .forEach(edits::add)));
        return edits;
    }

    // The conditions of the route's last gates that read the body, the nearest the throw first
    private static List<Condition> nearest(final Route route) {
        final List<Passed> gates = new ArrayList<>(route.getGates());
        Collections.reverse(gates);
        return gates.stream()
                .map(Passed::getInHandler)
                .filter(NearEdits::readsTheBody)
                .limit(MOST_GATES)
                .collect(Collectors.toList());
    }

    // A route ending in a throw at the frame given, a.b.C.method:12
    static boolean isThrowAt(final Route r, final String at) {
        return r.getEnd().getKind() == NodeKind.THROW && at.equals(String.format(Locale.ROOT, "%s.%s:%d",
                r.getMethod().getOwner().replace('/', '.'), r.getMethod().getName(), r.getEnd().getLine()));
    }

    private static boolean readsTheBody(final Condition c) {
        return c != null && Stream.of(c.getLeft(), c.getRight())
                .filter(Objects::nonNull)
                .anyMatch(t -> !t.fields().isEmpty());
    }
}
