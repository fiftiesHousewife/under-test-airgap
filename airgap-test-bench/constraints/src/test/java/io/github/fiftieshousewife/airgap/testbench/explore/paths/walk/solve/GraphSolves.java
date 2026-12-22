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
import java.lang.reflect.InvocationTargetException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.objectweb.asm.Type;

final class GraphSolves {

    private GraphSolves() {
    }

    @SuppressWarnings("unchecked")
    static synchronized List<Choice> chosen(final Object handler, final String name, final String start) {
        final Walker w = WalkFixtures.walker();
        final MethodRef ref = new MethodRef(Type.getInternalName(handler.getClass()), name, InAppSolves.TEXT_HANDLER);
        final Solve solve = new Solve(new InAppSolver(w), HandlerCall.builder()
                .app(GraphSolves.class.getClassLoader())
                .self(handler)
                .realArgs(Collections.singletonMap(1, start))
                .build(), Sessions.DISCARDED);
        solve.forgetEarlierSolves();
        solve.bodyAt = solve.bodySlot(ref.getOwner(), name, InAppSolves.TEXT_HANDLER);
        solve.body = (Map<String, Object>) JsonText.parseKeepingWholeNumbers(start);
        solve.exampleBody = solve.body;
        final HandlerGraph g = GraphFixtures.graphRead(w, ref);
        return BodyChoice.builder()
                .runs(holds -> GraphFixtures.run(w, g, holds))
                .judge(solve.evaluating::judgedOn)
                .edits(solve.edits::toHold)
                .build()
                .chosen(solve.body);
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
