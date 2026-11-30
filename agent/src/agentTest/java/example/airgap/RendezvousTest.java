package example.airgap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.tibco.tibrv.TibrvException;
import com.tibco.tibrv.TibrvListener;
import com.tibco.tibrv.TibrvMsg;
import com.tibco.tibrv.TibrvRvdTransport;
import com.tibco.tibrv.TibrvStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

// TIBCO Rendezvous sends through a daemon on the machine itself, so the network hooks see only loopback: the agent
// decides Rendezvous's own transports, sends and listeners. The classes are stand-ins with the real ones' names.
@Timeout(value = 10, unit = TimeUnit.SECONDS)
class RendezvousTest {

    @Test
    void refusesATransportAsAMachineWithNoDaemonWould() {
        final List<TibrvRvdTransport> made = new ArrayList<>();
        final Throwable refused = catchThrowable(() -> made.add(new TibrvRvdTransport("7533", ";239.1.1.1",
                "tcp:7500")));
        final Throwable byDefault = catchThrowable(() -> made.add(new TibrvRvdTransport()));

        assertAll(
                () -> assertThat(made).isEmpty(),
                () -> assertThat(refused).isInstanceOf(TibrvException.class)
                        .hasMessageContaining("tibrv:7533 network=;239.1.1.1 daemon=tcp:7500: refused by the airgap"),
                () -> assertThat(((TibrvException) refused).getStatus()).isEqualTo(TibrvStatus.DAEMON_NOT_FOUND),
                () -> assertThat(byDefault).isInstanceOf(TibrvException.class),
                () -> assertThat(ReportLines.about("tibrv:7533 ")).hasSize(1).allMatch(line -> line.contains(
                        "\"kind\":\"tibco-rv\"") && line.contains("\"outcome\":\"refused\"")),
                () -> assertThat(ReportLines.about("tibrv:7500 network= daemon=tcp:7500"))
                        .as("the default constructor, which calls another, is reported once").hasSize(1));
    }

    @Test
    void reportsEachSubjectSentAndListenedToOnAnAllowedService() throws TibrvException {
        final TibrvRvdTransport transport = new TibrvRvdTransport("7522", null, null);
        final TibrvMsg message = new TibrvMsg();
        message.setSendSubject("ORDERS.NEW");
        transport.send(message);
        final TibrvListener listener = new TibrvListener(new Object(), transport, "ORDERS.>");

        assertAll(
                () -> assertThat(message.wasSent()).isTrue(),
                () -> assertThat(listener.getSubject()).isEqualTo("ORDERS.>"),
                () -> assertThat(ReportLines.aboutExactly("tibrv:7522 send ORDERS.NEW")).hasSize(1)
                        .allMatch(line -> line.contains("\"outcome\":\"allowed\"")),
                () -> assertThat(ReportLines.aboutExactly("tibrv:7522 listen ORDERS.>")).hasSize(1),
                () -> assertThat(ReportLines.about("tibrv:7522 network=")).hasSize(1)
                        .allMatch(line -> line.contains("RendezvousTest")));
    }
}
