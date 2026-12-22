package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.NodeKind;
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
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * The bodies of a request, one for each route to the handler's return, chosen by walking the handler's graph. The
 * routes are found with the body's conditions left open, but for whether its loops are entered, each further route
 * ruling out a condition on the body an earlier one met. For each, the body is edited until every condition on the
 * body along it holds, each edit keeping those before it that held, then a run on the body must reach the return.
 * A condition the judge can't decide, such as whether a value is already in a table, is left to the values chosen.
 */
@Builder
public final class BodyChoice {

    private final Function<Function<Condition, Object>, GraphRun> runs;
    private final BiFunction<Map<String, Object>, Condition, Object> judge;
    private final BiFunction<Map<String, Object>, Condition, Map<String, Map<String, Object>>> edits;
    @Builder.Default
    private final int mostRoutes = 20;

    /** @return a body for each route to the return, edited from the one given, those whose run reaches it first */
    public List<Choice> chosen(final Map<String, Object> start) {
        final Map<Map<String, Object>, Choice> bodies = new LinkedHashMap<>();
        routes(start).stream()
                .map(r -> met(start, RouteConditions.bodyConditions(r)))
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
            runs.apply(ruledOut(start, out))
                    .first(BodyChoice::isReturn)
                    .ifPresent(r -> {
                        found.putIfAbsent(RouteConditions.texts(RouteConditions.bodyConditions(r)), r);
                        RouteConditions.bodyConditions(r).forEach(c -> todo.add(with(out, c)));
                    });
        }
        return new ArrayList<>(found.values());
    }

    private Function<Condition, Object> ruledOut(final Map<String, Object> start, final Set<Condition> out) {
        return c -> out.contains(c) ? Boolean.FALSE : open(start, c);
    }

    private Object open(final Map<String, Object> start, final Condition c) {
        return RouteConditions.onBody(c) && !RouteConditions.isLoop(c) ? c : judge.apply(start, c);
    }

    private static Set<Condition> with(final Set<Condition> out, final Condition c) {
        final Set<Condition> more = new HashSet<>(out);
        more.add(c);
        return more;
    }

    // The body edited until each condition holds that it fails, then the route a run on it takes to the return
    private Choice met(final Map<String, Object> start, final List<Condition> conditions) {
        final List<String> log = new ArrayList<>();
        Map<String, Object> body = start;
        for (int k = 0; k < conditions.size(); k++) {
            final Condition c = conditions.get(k);
            if (!Boolean.FALSE.equals(judge.apply(body, c))) {
                continue;
            }
            final Optional<Map.Entry<String, Map<String, Object>>> edit = keeping(body, c, conditions.subList(0, k));
            if (!edit.isPresent()) {
                log.add("no edit makes " + c + " hold");
                return new Choice(body, null, log);
            }
            log.add(edit.get().getKey() + " for " + c);
            body = edit.get().getValue();
        }
        return returning(body, log);
    }

    private Choice returning(final Map<String, Object> body, final List<String> log) {
        return new Choice(body, runs.apply(c -> judge.apply(body, c)).first(BodyChoice::isReturn).orElse(null), log);
    }

    private Optional<Map.Entry<String, Map<String, Object>>> keeping(final Map<String, Object> body,
            final Condition c, final List<Condition> earlier) {
        final List<Map.Entry<String, Map<String, Object>>> kept = edits.apply(body, c)
                .entrySet()
                .stream()
                .filter(e -> !Boolean.FALSE.equals(judge.apply(e.getValue(), c)))
                .filter(e -> earlier.stream()
                        .allMatch(before -> isKept(body, e.getValue(), before)))
                .collect(Collectors.toList());
        final Optional<Map.Entry<String, Map<String, Object>>> holds = kept.stream()
                .filter(e -> Boolean.TRUE.equals(judge.apply(e.getValue(), c)))
                .findFirst();
        return holds.isPresent() ? holds : kept.stream().findFirst();
    }

    // A condition that held still holds, and one undecided isn't made to fail
    private boolean isKept(final Map<String, Object> before, final Map<String, Object> after, final Condition c) {
        final Object now = judge.apply(after, c);
        return Boolean.TRUE.equals(judge.apply(before, c)) ? Boolean.TRUE.equals(now) : !Boolean.FALSE.equals(now);
    }

    private static boolean isReturn(final Route r) {
        return r.getEnd().getKind() == NodeKind.RETURN && r.getDepth() == 0;
    }
}
