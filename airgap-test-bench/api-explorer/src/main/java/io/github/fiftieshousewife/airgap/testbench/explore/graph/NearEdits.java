package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Passed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.GraphSolve;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Contradictions;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import lombok.Builder;

// The edits the gates on the body nearest a throw offer: on the route a run on the body takes to the throw (see
// ThrowRoutes), the gates whose condition reads the body: those reading a field the response names first, as where
// the code collects its errors and throws them together, with the gate just before each that decides whether that
// field is checked; then the last few others.
// Each edit is one that may make the condition's negation hold, so the request leaves the route there. In each group
// edits that leave a value out come first, as a value left out has no checks to meet and a value set may bring more;
// then the nearest gate's. An edit that sends a field the API document declares a list or an object as another kind is
// left out: the code then fails reading the body, past every check it makes. Each gate chosen is logged with the
// request it was chosen for, its condition and the edits it offered; and each route, with how many of its gates it
// passed and how many of those the body or the request's record decided
@Builder
final class NearEdits implements GraphLoop.Edits {

    private final GraphSolve solve;
    private final RequestEvidence evidence;
    private final Map<String, String> shapes;
    @Builder.Default
    private final Consumer<Map<String, Object>> log = ignoredLine -> { };

    @Override
    public List<Map.Entry<String, Map<String, Object>>> of(final Map<String, Object> body, final GraphSent sent) {
        final GateLog logs = new GateLog(log);
        final List<Map.Entry<String, Map<String, Object>>> edits = new ArrayList<>();
        ThrowRoutes.of(evidence.run(body, sent.getId()), sent.getFault())
                .map(route -> logs.route(sent.getId(), route))
                .map(route -> NearGates.nearest(route, sent.getResponse(),
                        ThrowRoutes.thrownFrom(sent.getFault().getFrames())))
                .ifPresent(groups -> groups.forEach(group -> edits.addAll(leftOutFirst(body, group.stream()
                        .flatMap(p -> logs.gate(sent.getId(), p.getInHandler(), at(body, p)).stream())
                        .collect(Collectors.toList())))));
        return edits;
    }

    private static List<Map.Entry<String, Map<String, Object>>> leftOutFirst(final Map<String, Object> body,
            final List<Map.Entry<String, Map<String, Object>>> edits) {
        final int values = valuesIn(body);
        edits.sort(Comparator.comparing(e -> valuesIn(e.getValue()) >= values));
        return edits;
    }

    // The edits to the body that may make the gate's condition fail, in the loops' passes it was passed in, each
    // keeping the body's shapes; none where the condition has no negation the solve can read
    private List<Map.Entry<String, Map<String, Object>>> at(final Map<String, Object> body, final Passed p) {
        final Condition negated = Contradictions.negated(p.getInHandler());
        return negated == null ? Collections.emptyList() : solve.edits(body, negated, p.rounds())
                .entrySet()
                .stream()
                .filter(e -> keepsTheShapes(body, e.getValue()))
                .filter(e -> !Boolean.TRUE.equals(solve.judge(e.getValue()).holds(p.getInHandler(), p.rounds())))
                .collect(Collectors.toList());
    }

    // How many values the body holds, at every depth
    static int valuesIn(final Object v) {
        if (v instanceof Map) {
            return ((Map<?, ?>) v).values().stream().mapToInt(NearEdits::valuesIn).sum();
        }
        return v instanceof List ? ((List<?>) v).stream().mapToInt(NearEdits::valuesIn).sum() : 1;
    }

    // Whether each field the document declares a list or an object that the edit changed is left out or is one; a
    // field the edit kept is judged by the code, whatever the document's example sent
    boolean keepsTheShapes(final Map<String, Object> body, final Map<String, Object> edited) {
        return shapes.entrySet()
                .stream()
                .filter(s -> !Objects.equals(body.get(s.getKey()), edited.get(s.getKey())))
                .allMatch(s -> isOfShape(edited.get(s.getKey()), s.getValue()));
    }

    private static boolean isOfShape(final Object v, final String shape) {
        return v == null || ("array".equals(shape) ? v instanceof List : v instanceof Map);
    }
}
