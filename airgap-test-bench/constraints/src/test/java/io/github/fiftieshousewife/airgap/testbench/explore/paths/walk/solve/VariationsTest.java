package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Variations;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class VariationsTest {

    @Test
    @DisplayName("A body is chosen for each side of a gate on the body whose sides meet again before the return")
    void choosesABodyForEachSideOfAGateWhoseSidesMeetAgain() {
        assertThat(GraphSolves.bodies(GraphSolves.offline(new Variations(), "create", "{\"name\":\"a\"}")))
                .containsExactlyInAnyOrder("{\"name\":\"a\"}", "{\"name\":\"a\",\"note\":0}");
    }
}
