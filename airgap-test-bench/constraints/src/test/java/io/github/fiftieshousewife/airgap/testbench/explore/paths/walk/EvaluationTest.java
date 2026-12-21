package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls.Looping;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls.Wrapped;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EvaluationTest {

    @Test
    @DisplayName("A check on an object built from constants is worked out, and a path it rules out is dropped")
    void dropsThePathsAConstantObjectRulesOut() {
        assertThat(WalkFixtures.paths(Wrapped.class, "create", "(Ljava/lang/String;)Ljava/lang/String;"))
                .extracting(WalkFixtures::described)
                .anySatisfy(p -> assertThat(p).contains("json.empty"))
                .noneSatisfy(p -> assertThat(p).containsAnyOf("note.route", "other.route"));
    }

    @Test
    @DisplayName("A value whose conditions call its own method with other constants is worked out only so deep")
    void stopsAValueThatCallsItsOwnMethod() {
        assertThat(WalkFixtures.paths(Looping.class, "create", "(Ljava/lang/String;)V"))
                .extracting(WalkFixtures::described)
                .anyMatch(p -> p.contains("level.matched"));
    }
}
