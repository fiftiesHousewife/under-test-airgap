package io.github.fiftieshousewife.airgap.agent.tibco;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agent.Target;
import org.junit.jupiter.api.Test;

class RendezvousTargetsTest {

    // Stands in for a Rendezvous transport.
    public static final class Transport {
        private final String service;

        Transport(final String service) {
            this.service = service;
        }

        // @return the service
        public String getService() {
            return service;
        }
    }

    // Stands in for a certified transport, which wraps a Rendezvous transport.
    public static final class Certified {
        // @return the wrapped transport
        public Transport getTransport() {
            return new Transport("7600");
        }
    }

    // Stands in for a message.
    public static final class Message {
        // @return the subject
        public String getSendSubject() {
            return "ORDERS.NEW";
        }
    }

    @Test
    void namesATransportByItsServiceWithTheDefaultsFilledIn() {
        final Target defaults = RendezvousTargets.ofTransport(null, null, "");
        final Target given = RendezvousTargets.ofTransport("7522", ";239.1.1.1", "tcp:rvhost:7500");

        assertAll(
                () -> assertThat(defaults.getName()).isEqualTo("7500"),
                () -> assertThat(defaults.text()).isEqualTo("tibrv:7500 network= daemon=tcp:7500"),
                () -> assertThat(given.getName()).isEqualTo("7522"),
                () -> assertThat(given.getDetail()).isEqualTo("network=;239.1.1.1 daemon=tcp:rvhost:7500"),
                () -> assertThat(given.isLocal()).isFalse());
    }

    @Test
    void namesASendOrListenerByItsTransportsServiceAndItsSubject() {
        final Object[] listener = {new Object(), new Transport(""), "ORDERS.>", null};

        assertAll(
                () -> assertThat(RendezvousTargets.ofSubject(new Transport("7522"), "send",
                        RendezvousTargets.read(new Message(), "getSendSubject")).text())
                        .isEqualTo("tibrv:7522 send ORDERS.NEW"),
                () -> assertThat(RendezvousTargets.ofSubject(new Certified(), "send", null).text())
                        .isEqualTo("tibrv:7600 send (unknown)"),
                () -> assertThat(RendezvousTargets.ofSubject(RendezvousTargets.transportIn(listener), "listen",
                        RendezvousTargets.subjectIn(listener)).text()).isEqualTo("tibrv:7500 listen ORDERS.>"),
                () -> assertThat(RendezvousTargets.ofSubject(null, "listen", null).getName()).isEqualTo("(unknown)"));
    }

    @Test
    void readsTextArgumentsAndNothingElse() {
        final Object[] arguments = {"7500", 1, null};

        assertAll(
                () -> assertThat(RendezvousTargets.text(arguments, 0)).isEqualTo("7500"),
                () -> assertThat(RendezvousTargets.text(arguments, 1)).isNull(),
                () -> assertThat(RendezvousTargets.text(arguments, 3)).isNull(),
                () -> assertThat(RendezvousTargets.subjectIn(1, null)).isNull(),
                () -> assertThat(RendezvousTargets.transportIn("x", null)).isNull(),
                () -> assertThat(RendezvousTargets.read(new Object(), "getSendSubject")).isNull());
    }

    @Test
    void tellsAConstructorCalledByAnotherOfItsClassFromOneCalledDirectly() {
        assertAll(
                () -> assertThat(RendezvousTargets.madeByAnotherConstructor(Made.class.getName())).isFalse(),
                () -> assertThat(new Made().nested).isTrue(),
                () -> assertThat(new Made(1).nested).isFalse());
    }

    private static final class Made {
        private final boolean nested;

        Made() {
            this(0);
        }

        Made(final int ignored) {
            nested = RendezvousTargets.madeByAnotherConstructor(Made.class.getName());
        }
    }
}
