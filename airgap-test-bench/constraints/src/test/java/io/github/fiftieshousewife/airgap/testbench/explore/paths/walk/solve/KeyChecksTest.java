package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.FlagOrShare;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.statics.CollectedUnsupported;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.GraphFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Passed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.Rounds;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Contradictions;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.EachKeys;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Offline;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class KeyChecksTest {

    private static final MethodRef CREATE = new MethodRef(Type.getInternalName(CollectedUnsupported.class), "create",
            "(Ljava/lang/String;)V");

    @Test
    @DisplayName("On each pass round the body's keys, a check on the key offers leaving out the key that pass holds")
    void offersLeavingOutTheKeyEachPassHolds() {
        final Walker w = WalkFixtures.walker();
        final Solve solve = GraphSolves.solve(w, new Asked(new CollectedUnsupported(), "create", "{}"), null);
        final Map<String, Object> body = twoKeys();
        assertThat(keyRoute(w, solve, body).getGates()
                .stream()
                .filter(p -> EachKeys.checksEachKey(p.getInHandler()))
                .map(p -> solve.edits.toHold(body, Contradictions.negated(p.getInHandler()), p.rounds()).keySet())
                .collect(Collectors.toList()))
                .containsExactly(Collections.singleton("leave out name"), Collections.singleton("leave out other"));
    }

    @Test
    @DisplayName("A check on each key against a static set its initializer builds from texts is judged offline")
    void judgesACheckOnAStaticSetOffline() {
        final Walker w = WalkFixtures.walker();
        final Condition check = keyCheck();
        assertThat(Offline.blocking(check, owner -> w.node(owner) != null)).isEmpty();
    }

    @Test
    @DisplayName("A static set its initializer builds from texts evaluates to those texts, with no class loaded")
    void evaluatesAStaticSetFromItsInitializer() throws Exception {
        final Walker w = WalkFixtures.walker();
        final Solve solve = GraphSolves.solve(w, new Asked(new CollectedUnsupported(), "create", "{}"), null);
        final Term set = Terms.within(keyCheck().getLeft())
                .filter(t -> t instanceof CallTo && "<init>".equals(((CallTo) t).getName()))
                .findFirst()
                .orElseThrow(IllegalStateException::new);
        assertThat(solve.evaluating.evaluate(set, 0)).isEqualTo(new HashSet<>(Arrays.asList("name", "amount")));
    }

    private static Condition keyCheck() {
        final Walker w = WalkFixtures.walker();
        final Solve solve = GraphSolves.solve(w, new Asked(new CollectedUnsupported(), "create", "{}"), null);
        return keyRoute(w, solve, twoKeys()).getGates()
                .stream()
                .map(Passed::getInHandler)
                .filter(EachKeys::checksEachKey)
                .findFirst()
                .orElseThrow(IllegalStateException::new);
    }

    private static Route keyRoute(final Walker w, final Solve solve, final Map<String, Object> body) {
        return GraphFixtures.ending(GraphFixtures.runOver(w, GraphFixtures.graphRead(w, CREATE))
                .judge(GraphSolves.judging(w, solve, false).apply(body))
                .build(), "java/lang/IllegalArgumentException")
                .orElseThrow(IllegalStateException::new);
    }

    private static Map<String, Object> twoKeys() {
        final Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "x");
        body.put("other", 1);
        return body;
    }

    @Test
    @DisplayName("A flag the body sends false is judged on it, through the helper that reads it or gives null")
    void judgesAFlagTheBodySends() {
        final Walker w = WalkFixtures.walker();
        final Solve solve = GraphSolves.solve(w, new Asked(new FlagOrShare(), "create",
                "{\"enabled\":false,\"share\":0}"), null);
        final Condition flag = GraphFixtures.routeTo(new MethodRef(Type.getInternalName(FlagOrShare.class), "create",
                        "(Ljava/lang/String;)V"), "java/lang/IllegalStateException")
                .flatMap(r -> r.getGates()
                        .stream()
                        .map(Passed::getInHandler)
                        .filter(c -> String.valueOf(c).contains("TRUE.equals"))
                        .findFirst())
                .orElseThrow(IllegalStateException::new);
        assertThat(solve.evaluating.judgedOn(solve.body, flag, Rounds.NONE)).isEqualTo(Boolean.FALSE);
    }
}
