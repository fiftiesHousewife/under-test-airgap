package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BlockedWritesTest {

    @Test
    @DisplayName("A call the agent blocked from changing rows, wrapped or not, is unknown and kept as a write blocked;"
            + " any other throw is the call's own")
    void keepsEachBlockedWrite() {
        final BlockedWrites writes = new BlockedWrites(Blocked.class.getName());
        final Object wrapped = writes.outcome("Loans.save", new IllegalStateException(new Blocked()));
        final Object own = writes.outcome("Loans.check", new IllegalArgumentException("loan.invalid"));
        assertAll(
                () -> assertThat(wrapped).isSameAs(Outcomes.UNKNOWN),
                () -> assertThat(own).isInstanceOf(Thrown.class),
                () -> assertThat(writes.byCall()).isEqualTo(Collections.singletonMap("Loans.save", "(INSERT)")));
    }

    private static final class Blocked extends RuntimeException {

        private static final long serialVersionUID = 1L;

        Blocked() {
            super("(INSERT)");
        }
    }
}
