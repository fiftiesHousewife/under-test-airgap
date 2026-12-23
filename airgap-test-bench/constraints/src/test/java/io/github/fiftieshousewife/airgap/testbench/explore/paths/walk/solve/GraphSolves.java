package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.BodySlots;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.Declarations;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.PathSlots;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.HandlerCall;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.GraphFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.HandlerGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.NodeKind;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.BodyChoice;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Choice;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.RowsFound;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.RoundJudge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Offline;
import java.lang.reflect.InvocationTargetException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.objectweb.asm.tree.MethodNode;

final class GraphSolves {

    private static final int MOST_THROW_ROUTES = 8;

    private GraphSolves() {
    }

    static List<Choice> chosen(final Object handler, final String name, final String start) {
        return chosen(new Asked(handler, name, start), handler, RowsFound.NONE_RECORDED);
    }

    // As chosen, each repository call answered with the rows given
    static List<Choice> chosenWith(final Object handler, final String start, final RowsFound found) {
        return chosen(new Asked(handler, "create", start), handler, found);
    }

    // As chosen, judging only what needs no application running: no handler object, and no call of its classes
    static List<Choice> offline(final Object handler, final String name, final String start) {
        return chosen(new Asked(handler, name, start), null, RowsFound.NONE_RECORDED);
    }

    private static synchronized List<Choice> chosen(final Asked asked, final Object self, final RowsFound found) {
        final Walker w = WalkFixtures.walker();
        final Solve solve = solve(w, asked, self);
        final HandlerGraph g = GraphFixtures.graphRead(w, asked.ref());
        return BodyChoice.builder()
                .runs(judge -> GraphFixtures.runOver(w, g)
                        .judge(judge)
                        .rowsFound(found)
                        .build())
                .judging(judging(w, solve, self != null))
                .edits(solve.edits::toHold)
                .build()
                .chosen(solve.body);
    }

    // The routes to throws the run on the body takes, offline, whose throw's text holds the text given
    static synchronized List<Route> throwsOf(final Object handler, final String start, final String thrown) {
        final Walker w = WalkFixtures.walker();
        final Asked asked = new Asked(handler, "create", start);
        final Solve solve = solve(w, asked, null);
        return GraphFixtures.runOver(w, GraphFixtures.graphRead(w, asked.ref()))
                .judge(judging(w, solve, false).apply(solve.body))
                .rowsFound(RowsFound.NONE_RECORDED)
                .build()
                .all(r -> r.getEnd().getKind() == NodeKind.THROW && String.valueOf(r.getEnd().getValue())
                        .contains(thrown), MOST_THROW_ROUTES);
    }

    static Function<Map<String, Object>, RoundJudge> judging(final Walker w, final Solve solve, final boolean online) {
        return body -> new BodyJudge(solve, body, c -> online || isOffline(w, c) ? c : null);
    }

    static boolean isOffline(final Walker w, final Condition c) {
        return Offline.decides(c, owner -> w.node(owner) != null);
    }

    @SuppressWarnings("unchecked")
    static Solve solve(final Walker w, final Asked asked, final Object self) {
        final MethodRef ref = asked.ref();
        final int bodyAt = BodySlots.of(declared(w, ref), ref.getDesc());
        final Solve solve = new Solve(new InAppSolver(w), HandlerCall.builder()
                .app(GraphSolves.class.getClassLoader())
                .self(self)
                .realArgs(Collections.singletonMap(bodyAt, asked.start()))
                .build());
        solve.forgetEarlierSolves();
        solve.bodyAt = bodyAt;
        solve.body = (Map<String, Object>) JsonText.parseKeepingWholeNumbers(asked.start());
        solve.exampleBody = solve.body;
        return solve;
    }

    // The handler's slots a path's variables are bound to, by the variables' names
    static Map<Integer, String> paths(final Object handler, final String name) {
        final MethodRef ref = new Asked(handler, name, "{}").ref();
        return PathSlots.of(declared(WalkFixtures.walker(), ref), ref.getDesc());
    }

    private static List<MethodNode> declared(final Walker w, final MethodRef ref) {
        return Declarations.of(w::node, ref.getOwner(), w.method(ref.getOwner(), ref.getName(), ref.getDesc()));
    }

    // Each body the walk says returns, sent to the handler: what it threw, or "returned"
    static List<String> sent(final Object handler, final String name, final List<Choice> choices) {
        return choices.stream()
                .filter(c -> c.getRoute() != null)
                .map(c -> outcome(handler, name, JsonWriting.of(c.getBody())))
                .collect(Collectors.toList());
    }

    private static String outcome(final Object handler, final String name, final String body) {
        try {
            handler.getClass().getMethod(name, String.class).invoke(handler, body);
            return "returned";
        } catch (InvocationTargetException e) {
            return body + " threw " + e.getCause();
        } catch (ReflectiveOperationException e) {
            return body + " not sent: " + e;
        }
    }

    static List<String> bodies(final List<Choice> choices) {
        return choices.stream()
                .filter(c -> c.getRoute() != null)
                .map(c -> JsonWriting.of(c.getBody()))
                .collect(Collectors.toList());
    }
}
