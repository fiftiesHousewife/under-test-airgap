package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.text.FailureText;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.PathFields;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Passed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.GraphSolve;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Contradictions;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Builder;

// The edits the gates on the body nearest a throw offer: on the route a run on the body takes to the throw (see
// ThrowRoutes), the gates whose condition reads the body: those reading a field the
// response names first, as where the code collects its errors and throws them together, then the last few others.
// Each edit is one that may make the condition's negation hold, so the request leaves the route there. In each group
// edits that leave a value out come first, as a value left out has no checks to meet and a value set may bring more;
// then the nearest gate's. An edit that sends a field the API document declares a list or an object as another kind is
// left out: the code then fails reading the body, past every check it makes. Each gate chosen is logged with the
// request it was chosen for, its condition and the edits it offered; and each route, with how many of its gates it
// passed and how many of those the body or the request's record decided
@Builder
final class NearEdits implements GraphLoop.Edits {

    private static final int MOST_GATES = 3;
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
                .map(route -> nearest(route, sent.getResponse(), ThrowRoutes.thrownFrom(sent.getFault().getFrames())))
                .ifPresent(groups -> groups.forEach(group -> edits.addAll(leftOutFirst(body, group.stream()
                        .flatMap(c -> logs.gate(sent.getId(), c, at(body, c)).stream())
                        .collect(Collectors.toList())))));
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

    // The conditions of the route's gates that read the body, the nearest the throw first, in three groups: those
    // reading a field the response names; the last few of the others; then a few more in the methods of the throw's
    // frames, each reading a field none before it reads, as the branches there led it to the throw
    static List<List<Condition>> nearest(final Route route, final String response, final List<String> frames) {
        final List<Passed> onBody = new ArrayList<>(route.getGates());
        Collections.reverse(onBody);
        onBody.removeIf(p -> !readsTheBody(p.getInHandler()));
        final Set<String> named = FailureText.named(response, onBody.stream()
                .flatMap(p -> PathFields.fields(p.getInHandler()).stream())
                .collect(Collectors.toSet()));
        final List<Condition> onNamed = conditions(onBody.stream()
                .filter(p -> PathFields.fields(p.getInHandler()).stream().anyMatch(named::contains)), onBody.size());
        final List<Condition> last = conditions(onBody.stream()
                .filter(p -> !onNamed.contains(p.getInHandler())), MOST_GATES);
        final Set<String> inFrames = frames.stream()
                .map(f -> f.substring(0, Math.max(0, f.lastIndexOf(':'))))
                .collect(Collectors.toSet());
        return Arrays.asList(onNamed, last, newFields(onBody.stream()
                .filter(p -> inFrames.contains(methodOf(p)))
                .map(Passed::getInHandler), Stream.concat(onNamed.stream(), last.stream())));
    }

    // The first few conditions each reading a field none before it, offered already or taken here, reads
    private static List<Condition> newFields(final Stream<Condition> gates, final Stream<Condition> offered) {
        final Set<String> read = offered.flatMap(c -> PathFields.fields(c).stream())
                .collect(Collectors.toCollection(HashSet::new));
        return gates.filter(c -> PathFields.fields(c).stream().anyMatch(f -> !read.contains(f)))
                .peek(c -> read.addAll(PathFields.fields(c)))
                .limit(MOST_GATES)
                .collect(Collectors.toList());
    }

    private static List<Condition> conditions(final Stream<Passed> gates, final int most) {
        return gates.map(Passed::getInHandler)
                .distinct()
                .limit(most)
                .collect(Collectors.toList());
    }

    private static String methodOf(final Passed p) {
        final MethodRef m = p.getMethod();
        return m == null ? "" : String.format(Locale.ROOT, "%s.%s", m.getOwner().replace('/', '.'), m.getName());
    }

    private static boolean readsTheBody(final Condition c) {
        return c != null && Stream.of(c.getLeft(), c.getRight())
                .filter(Objects::nonNull)
                .anyMatch(t -> !t.fields().isEmpty());
    }
}
