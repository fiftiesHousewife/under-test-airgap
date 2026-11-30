package io.github.fiftieshousewife.airgap.agent.tibco;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.tibco.tibrv.TibrvException;
import com.tibco.tibrv.TibrvStatus;
import java.io.IOException;
import org.junit.jupiter.api.Test;

class RendezvousRefusalsTest {

    private final IOException refusal = new IOException("tibrv:7500: refused by the airgap agent");

    @Test
    void throwsTibrvExceptionWithDaemonNotFoundAsAMachineWithNoDaemonWould() {
        final Throwable thrown = RendezvousRefusals.of(TibrvStatus.class, refusal);

        assertAll(
                () -> assertThat(thrown).isInstanceOf(TibrvException.class)
                        .hasMessage("tibrv:7500: refused by the airgap agent (as if no Rendezvous daemon could be"
                                + " reached)"),
                () -> assertThat(((TibrvException) thrown).getStatus()).isEqualTo(TibrvStatus.DAEMON_NOT_FOUND));
    }

    @Test
    void throwsTheAgentsOwnRefusalWhereRendezvousCantBeSeen() {
        assertThat(RendezvousRefusals.of(String.class, refusal)).isSameAs(refusal);
    }
}
