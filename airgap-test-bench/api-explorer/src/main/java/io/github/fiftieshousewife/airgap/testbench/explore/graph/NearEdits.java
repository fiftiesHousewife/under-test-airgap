package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.FailureText;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.PathFields;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.NodeKind;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Passed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.GraphSolve;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Contradictions;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.Fault;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;

// The edits the gates on the body nearest a throw offer: on the route a run on the body takes to the frame the agent
// kept the throw at, toward its exception's type, the gates whose condition reads the body: those reading a field the
// response names first, as where the code collects its errors and throws them together, then the last few others.
// Each edit is one that may make the condition's negation hold, so the request leaves the route there. In each group
// edits that leave a value out come first, as a value left out has no checks to meet and a value set may bring more;
// then the nearest gate's. An edit that sends a field the API document declares a list or an object as another kind is
// left out: the code then fails reading the body, past every check it makes. Each gate chosen is logged with the
// request it was chosen for, its condition and how many edits it offered, the solve's and those kept
@Builder
final class NearEdits implements GraphLoop.Edits {

    private static final int MOST_GATES = 3;
    private static final int SHOWN = 300;
    private final GraphSolve solve;
    private final RequestEvidence evidence;
    private final Map<String, String> shapes;
    @Builder.Default
    private final Consumer<Map<String, Object>> log = ignoredLine -> { };

    @Override
    public List<Map.Entry<String, Map<String, Object>>> of(final Map<String, Object> body, final GraphSent sent) {
        final Fault fault = sent.getFault();
        final List<Map.Entry<String, Map<String, Object>>> edits = new ArrayList<>();
        evidence.run(body, sent.getId())
                .toward(fault.getException().replace('.', '/'))
                .build()
                .first(r -> isThrowAt(r, fault.getAt()))
                .ifPresent(route -> nearest(route, sent.getResponse()).forEach(group -> edits.addAll(
                        leftOutFirst(body, group.stream()
                                .flatMap(c -> logged(sent.getId(), c, at(body, c)).stream())
                                .collect(Collectors.toList())))));
        return edits;
    }

    private List<Map.Entry<String, Map<String, Object>>> logged(final String id, final Condition c,
            final List<Map.Entry<String, Map<String, Object>>> edits) {
        final String shown = String.valueOf(c);
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("gate_for", id);
        line.put("condition", shown.length() > SHOWN ? shown.substring(0, SHOWN) : shown);
        line.put("edits", edits.stream().map(Map.Entry::getKey).collect(Collectors.toList()));
        log.accept(line);
        return edits;
    }

    private static List<Map.Entry<String, Map<String, Object>>> leftOutFirst(final Map<String, Object> body,
            final List<Map.Entry<String, Map<String, Object>>> edits) {
        final int values = valuesIn(body);
        edits.sort(Comparator.comparing(e -> valuesIn(e.getValue()) >= values));
        return edits;
    }

    // The edits to the body that may make the gate's condition fail, each keeping the body's shapes; none where the
    // condition has no negation the solve can read
    private List<Map.Entry<String, Map<String, Object>>> at(final Map<String, Object> body, final Condition c) {
        final Condition negated = Contradictions.negated(c);
        return negated == null ? Collections.emptyList() : solve.edits(body, negated)
                .entrySet()
                .stream()
                .filter(e -> keepsTheShapes(e.getValue()))
                .filter(e -> !Boolean.TRUE.equals(solve.judged(e.getValue(), c)))
                .collect(Collectors.toList());
    }

    // How many values the body holds, at every depth
    static int valuesIn(final Object v) {
        if (v instanceof Map) {
            return ((Map<?, ?>) v).values().stream().mapToInt(NearEdits::valuesIn).sum();
        }
        return v instanceof List ? ((List<?>) v).stream().mapToInt(NearEdits::valuesIn).sum() : 1;
    }

    // Whether each field the document declares a list or an object is left out or is one
    boolean keepsTheShapes(final Map<String, Object> body) {
        return shapes.entrySet()
                .stream()
                .allMatch(s -> isOfShape(body.get(s.getKey()), s.getValue()));
    }

    private static boolean isOfShape(final Object v, final String shape) {
        return v == null || ("array".equals(shape) ? v instanceof List : v instanceof Map);
    }

    // The conditions of the route's gates that read the body, the nearest the throw first, in two groups: those reading
    // a field the response names, then the last few of the others
    static List<List<Condition>> nearest(final Route route, final String response) {
        final List<Passed> gates = new ArrayList<>(route.getGates());
        Collections.reverse(gates);
        final List<Condition> onBody = gates.stream()
                .map(Passed::getInHandler)
                .filter(NearEdits::readsTheBody)
                .distinct()
                .collect(Collectors.toList());
        final Set<String> named = FailureText.named(response, onBody.stream()
                .flatMap(c -> PathFields.fields(c).stream())
                .collect(Collectors.toSet()));
        final List<Condition> onNamed = onBody.stream()
                .filter(c -> PathFields.fields(c).stream().anyMatch(named::contains))
                .collect(Collectors.toList());
        return Arrays.asList(onNamed, onBody.stream()
                .filter(c -> !onNamed.contains(c))
                .limit(MOST_GATES)
                .collect(Collectors.toList()));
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
