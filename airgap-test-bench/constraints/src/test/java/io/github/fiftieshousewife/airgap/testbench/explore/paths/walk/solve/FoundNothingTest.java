package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Approvals;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.Choice;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FoundNothingTest {

    private static final Approvals UNREACHABLE = new Approvals(
            ignoredEntity -> {
                throw new IllegalStateException("no database");
            },
            () -> {
                throw new IllegalStateException("no settings");
            });

    @Test
    @DisplayName("A route needing a row the stub finds none of ends in its throw, so the body's route is taken")
    void takesTheRouteThatNeedsNoRow() {
        final Choice first = GraphSolves.chosen(UNREACHABLE, "create", "{\"name\":\"a\"}").get(0);
        assertThat(first.getRoute().getGates())
                .noneMatch(p -> String.valueOf(p.getInHandler()).contains("findPending"));
    }
}
