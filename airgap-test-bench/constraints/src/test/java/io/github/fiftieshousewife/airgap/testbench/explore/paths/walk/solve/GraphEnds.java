package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.GraphFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.HandlerGraph;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.NodeKind;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Passed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.RoundJudge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.Rounds;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.stream.Collectors;

final class GraphEnds {

    private GraphEnds() {
    }

    // Where every route the run takes for the body with each gate decided ends: "returned", or what it throws
    static List<String> decidedEnds(final Asked asked, final boolean online) {
        final Walker w = WalkFixtures.walker();
        final Solve solve = GraphSolves.solve(w, asked, online ? asked.handler() : null);
        final HandlerGraph g = GraphFixtures.graphRead(w, asked.ref());
        return GraphFixtures.runOver(w, g)
                .judge(judge(w, solve, online))
                .build()
                .all(GraphEnds::ends, 50)
                .stream()
                .filter(r -> r.getGates().stream().allMatch(Passed::isDecided))
                .map(GraphEnds::endOf)
                .distinct()
                .collect(Collectors.toList());
    }

    // The gates left undecided on each route the run takes for the body, each as its condition
    static List<String> undecidedGates(final Asked asked) {
        final Walker w = WalkFixtures.walker();
        final Solve solve = GraphSolves.solve(w, asked, asked.handler());
        final HandlerGraph g = GraphFixtures.graphRead(w, asked.ref());
        return GraphFixtures.runOver(w, g)
                .judge(judge(w, solve, true))
                .build()
                .all(GraphEnds::ends, 50)
                .stream()
                .flatMap(r -> r.getGates().stream())
                .filter(p -> !p.isDecided())
                .map(p -> p.getGate().getLine() + ": " + p.getInHandler())
                .distinct()
                .collect(Collectors.toList());
    }

    // How the judge stands on each path to a throw of the message given, for the body
    static List<State> pathStates(final Asked asked, final String message) {
        final Walker w = WalkFixtures.walker();
        final Solve solve = GraphSolves.solve(w, asked, asked.handler());
        return w.paths(asked.ref().getOwner(), asked.name(), InAppSolves.TEXT_HANDLER)
                .stream()
                .filter(p -> String.valueOf(p.getSite()).contains("\"" + message + "\""))
                .map(solve.judging::judge)
                .collect(Collectors.toList());
    }

    // The solve's judge of the body, offline judging only what needs none of the handler's state
    private static RoundJudge judge(final Walker w, final Solve solve, final boolean online) {
        return new RoundJudge() {
            @Override
            public Object holds(final Condition c, final Rounds rounds) {
                return online || GraphSolves.isOffline(w, c) ? solve.evaluating.judgedOn(solve.body, c, rounds)
                        : Solve.UNKNOWN;
            }

            @Override
            public Object items(final Term list, final Rounds rounds) {
                return online || GraphSolves.isOffline(w, new Condition("==", list, new Const(null)))
                        ? solve.evaluating.on(solve.body, () -> solve.merges.members.items.within(rounds,
                                () -> solve.merges.members.items.count(list)))
                        : Solve.UNKNOWN;
            }
        };
    }

    private static boolean ends(final Route r) {
        return r.isThrownOut() || r.getEnd().getKind() == NodeKind.RETURN && r.getDepth() == 0;
    }

    private static String endOf(final Route r) {
        return r.getEnd().getKind() == NodeKind.RETURN ? "returned"
                : r.getMethod().getName() + ":" + r.getEnd().getLine();
    }

    // What the handler does with the body: "returned", or the method and line that throws
    static String realEnd(final Asked asked) {
        try {
            asked.handler().getClass().getMethod(asked.name(), String.class).invoke(asked.handler(), asked.start());
            return "returned";
        } catch (InvocationTargetException e) {
            final StackTraceElement at = e.getCause().getStackTrace()[0];
            return at.getMethodName() + ":" + at.getLineNumber();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
