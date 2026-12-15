package io.github.fiftieshousewife.airgap.dialects;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// With no agent attached, as in these tests, the stand-in's own work just runs; with one, the Petclinic example on the
// stand-in driver shows it goes unrecorded
class AgentsOwnWorkTest {

    @Test
    void runsTheWorkWithNoAgentAttached() throws Exception {
        assertThat(StatementListener.NONE.unrecorded(() -> "done")).isEqualTo("done");
    }
}
