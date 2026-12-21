package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ReadOnlyMarkTest {

    @Test
    @DisplayName("With no airgap agent attached, the solve doesn't start, as nothing would block its writes")
    void stopsTheSolveWithNoAgent() {
        assertThatThrownBy(() -> ReadOnlyMark.reading("example.NoAgent", () -> "solved"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("only with the airgap agent attached");
    }
}
