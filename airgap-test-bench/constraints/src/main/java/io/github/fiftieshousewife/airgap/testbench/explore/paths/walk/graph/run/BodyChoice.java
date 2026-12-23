package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.NodeKind;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.RoundJudge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.Rounds;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * The bodies of a request, one for each route to the handler's return, chosen by walking the handler's graph. The
 * routes are found with the body's conditions left open, but for how many times its loops go round, each further
 * route ruling out a condition on the body an earlier one met. For each, the body is edited until every condition on
 * the body along it holds, each judged in the loops' passes it was passed in, each edit keeping those before it that
 * held, then a run on the body must reach the return.
 * A condition the judge can't decide, such as whether a value is already in a table, is left to the values chosen.
 */
@Builder
public final class BodyChoice {

    private final Function<RoundJudge, GraphRun> runs;
    private final Function<Map<String, Object>, RoundJudge> judging;
    private final GateEdits edits;
    @Builder.Default
    private final int mostRoutes = 20;

    /** @return a body for each route to the return, edited from the one given, those whose run reaches it first */
    public List<Choice> chosen(final Map<String, Object> start) {
        final Map<Map<String, Object>, Choice> bodies = new LinkedHashMap<>();
        routes(start).stream()
                .map(r -> met(start, RouteConditions.bodyGates(r)))
                .forEach(c -> bodies.merge(c.getBody(), c, (a, b) -> a.getRoute() != null ? a : b));
        return bodies.values()
                .stream()
                .sorted((a, b) -> Boolean.compare(a.getRoute() == null, b.getRoute() == null))
                .collect(Collectors.toList());
    }

    // The routes to the return with the body's conditions open: the first, then for each condition on the body along
    // a route found, the first route with it ruled out, those ruling out fewer first
    private List<Route> routes(final Map<String, Object> start) {
        final Map<List<String>, Route> found = new LinkedHashMap<>();
        final Deque<Set<Condition>> todo = new ArrayDeque<>(Collections.singleton(Collections.emptySet()));
        final Set<Set<Condition>> tried = new HashSet<>();
        while (!todo.isEmpty() && found.size() < mostRoutes && tried.size() < mostRoutes * mostRoutes) {
            final Set<Condition> out = todo.poll();
            if (!tried.add(out)) {
                continue;
            }
            runs.apply(new RuledOut(judging.apply(start), out))
                    .first(BodyChoice::isReturn)
                    .ifPresent(r -> {
                        found.putIfAbsent(RouteConditions.texts(RouteConditions.bodyGates(r)), r);
                        RouteConditions.bodyGates(r).forEach(p -> todo.add(with(out, p.getInHandler())));
                    });
        }
        return new ArrayList<>(found.values());
    }

    private static Set<Condition> with(final Set<Condition> out, final Condition c) {
        final Set<Condition> more = new HashSet<>(out);
        more.add(c);
        return more;
    }

    // The body edited until each condition holds that it fails, then the route a run on it takes to the return
    private Choice met(final Map<String, Object> start, final List<Passed> gates) {
        final List<String> log = new ArrayList<>();
        Map<String, Object> body = start;
        for (int k = 0; k < gates.size(); k++) {
            final Passed p = gates.get(k);
            if (!Boolean.FALSE.equals(judged(body, p))) {
                continue;
            }
            final Optional<Map.Entry<String, Map<String, Object>>> edit = keeping(body, p, gates.subList(0, k));
            if (!edit.isPresent()) {
                log.add("no edit makes " + p.getInHandler() + " hold");
                return new Choice(body, null, log);
            }
            log.add(edit.get().getKey() + " for " + p.getInHandler());
            body = edit.get().getValue();
        }
        return returning(body, log);
    }

    private Choice returning(final Map<String, Object> body, final List<String> log) {
        return new Choice(body, runs.apply(judging.apply(body)).first(BodyChoice::isReturn).orElse(null), log);
    }

    private Object judged(final Map<String, Object> body, final Passed p) {
        return judging.apply(body).holds(p.getInHandler(), p.rounds());
    }

    private Optional<Map.Entry<String, Map<String, Object>>> keeping(final Map<String, Object> body,
            final Passed p, final List<Passed> earlier) {
        final List<Map.Entry<String, Map<String, Object>>> kept = edits.of(body, p.getInHandler(), p.rounds())
                .entrySet()
                .stream()
                .filter(e -> !Boolean.FALSE.equals(judged(e.getValue(), p)))
                .filter(e -> earlier.stream()
                        .allMatch(before -> isKept(body, e.getValue(), before)))
                .collect(Collectors.toList());
        final Optional<Map.Entry<String, Map<String, Object>>> holds = kept.stream()
                .filter(e -> Boolean.TRUE.equals(judged(e.getValue(), p)))
                .findFirst();
        return holds.isPresent() ? holds : kept.stream().findFirst();
    }

    // A condition that held still holds, and one undecided isn't made to fail
    private boolean isKept(final Map<String, Object> before, final Map<String, Object> after, final Passed p) {
        final Object now = judged(after, p);
        return Boolean.TRUE.equals(judged(before, p)) ? Boolean.TRUE.equals(now) : !Boolean.FALSE.equals(now);
    }

    /** @return whether the route ends at the handler's own return, not a return of a method it called */
    public static boolean isReturn(final Route r) {
        return r.getEnd().getKind() == NodeKind.RETURN && r.getDepth() == 0;
    }

    /** The edits to a body that may make a condition hold, by what each changes, in the loops' passes given. */
    @FunctionalInterface
    public interface GateEdits {

        /** @return each edit, by what it changes */
        Map<String, Map<String, Object>> of(Map<String, Object> body, Condition c, Rounds rounds);
    }
}
