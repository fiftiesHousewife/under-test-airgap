package io.github.fiftieshousewife.airgap.agent.files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.OwnWork;
import org.junit.jupiter.api.Test;

// The agent's own work nests: writing out a stand-in's table makes a file write, whose decision is own work too, and
// its end must leave the rest of the table's writing out unchecked
class OwnWorkTest {

    @Test
    void staysUncheckedUntilTheOutermostWorkEnds() {
        final OwnWork work = Gate.ownWork();
        work.starts();
        work.starts();
        work.ends();
        final boolean afterInner = Gate.isDeciding();
        work.ends();
        assertAll(
                () -> assertThat(afterInner).isTrue(),
                () -> assertThat(Gate.isDeciding()).isFalse());
    }
}
