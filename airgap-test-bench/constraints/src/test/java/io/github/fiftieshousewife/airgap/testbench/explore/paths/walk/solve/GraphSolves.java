package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.BodyChoice;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Choice;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.GraphFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.HandlerGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.RowsFound;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.FoundRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.RecordedRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Offline;
import java.lang.reflect.InvocationTargetException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.objectweb.asm.Type;

final class GraphSolves {

    private GraphSolves() {
    }

    static List<Choice> chosen(final Object handler, final String name, final String start) {
        return chosen(new Asked(handler, name, start), handler, ignoredWalker -> RowsFound.NONE_RECORDED);
    }

    // As chosen, each repository call answered with the rows the queries given found
    static List<Choice> chosen(final Object handler, final String start, final List<FoundRows> found) {
        return chosen(new Asked(handler, "create", start), handler, w -> new RecordedRows(w, found));
    }

    // As chosen, judging only what needs no application running: no handler object, and no call of its classes
    static List<Choice> offline(final Object handler, final String name, final String start) {
        return chosen(new Asked(handler, name, start), null, ignoredWalker -> RowsFound.NONE_RECORDED);
    }

    private static synchronized List<Choice> chosen(final Asked asked, final Object self,
            final Function<Walker, RowsFound> rows) {
        final Walker w = WalkFixtures.walker();
        final Solve solve = solve(w, asked, self);
        final HandlerGraph g = GraphFixtures.graphRead(w, asked.ref());
        final RowsFound found = rows.apply(w);
        return BodyChoice.builder()
                .runs(holds -> GraphFixtures.runOver(w, g)
                        .holds(holds)
                        .rowsFound(found)
                        .build())
                .judge(self == null
                        ? (b, c) -> isOffline(w, c) ? solve.evaluating.judgedOn(b, c) : c
                        : solve.evaluating::judgedOn)
                .edits(solve.edits::toHold)
                .build()
                .chosen(solve.body);
    }

    private static boolean isOffline(final Walker w, final Condition c) {
        return Offline.decides(c, owner -> w.node(owner) != null);
    }

    @SuppressWarnings("unchecked")
    private static Solve solve(final Walker w, final Asked asked, final Object self) {
        final Solve solve = new Solve(new InAppSolver(w), HandlerCall.builder()
                .app(GraphSolves.class.getClassLoader())
                .self(self)
                .realArgs(Collections.singletonMap(1, asked.start()))
                .build(), Sessions.DISCARDED);
        solve.forgetEarlierSolves();
        solve.bodyAt = solve.bodySlot(asked.ref().getOwner(), asked.name(), InAppSolves.TEXT_HANDLER);
        solve.body = (Map<String, Object>) JsonText.parseKeepingWholeNumbers(asked.start());
        solve.exampleBody = solve.body;
        return solve;
    }

    private record Asked(Object handler, String name, String start) {

        MethodRef ref() {
            return new MethodRef(Type.getInternalName(handler.getClass()), name, InAppSolves.TEXT_HANDLER);
        }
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
