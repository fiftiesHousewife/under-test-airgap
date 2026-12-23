package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.CollectedUnsupported;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.FlagOrShare;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.GraphFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Passed;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.loops.Rounds;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.Contradictions;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis.EachKeys;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class KeyChecksTest {

    private static final MethodRef CREATE = new MethodRef(Type.getInternalName(CollectedUnsupported.class), "create",
            "(Ljava/lang/String;)V");

    @Test
    @DisplayName("Outside the application, a check on each key against a static set leaves out the keys it fails")
    void leavesOutTheKeysACheckOnAStaticSetFails() {
        final Walker w = WalkFixtures.walker();
        final Solve solve = GraphSolves.solve(w, new Asked(new CollectedUnsupported(), "create",
                "{\"name\":\"x\",\"other\":1}"), null);
        final Condition check = GraphFixtures.routeTo(CREATE, "java/lang/IllegalArgumentException")
                .flatMap(r -> r.getGates()
                        .stream()
                        .map(Passed::getInHandler)
                        .filter(EachKeys::checksEachKey)
                        .findFirst())
                .orElseThrow(IllegalStateException::new);
        assertThat(solve.edits.toHold(solve.body, Contradictions.negated(check)).values())
                .containsExactly(Collections.singletonMap("name", "x"));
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
