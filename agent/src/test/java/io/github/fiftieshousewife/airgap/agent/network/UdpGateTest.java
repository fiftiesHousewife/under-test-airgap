package io.github.fiftieshousewife.airgap.agent.network;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agent.RecordedCalls;
import io.github.fiftieshousewife.airgap.agent.TestGate;
import java.io.UncheckedIOException;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.PortUnreachableException;
import java.net.UnknownHostException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

// What a DatagramSocket's hooks decide, the datagram channel behind it (from JDK 15) leaves alone, until the socket's
// call is done; a call made inside another, as a subclass's send calling its parent's, leaves the outer one decided.
class UdpGateTest {

    private static final InetSocketAddress ALLOWED = new InetSocketAddress("192.0.2.9", 53);
    private static final InetSocketAddress REFUSED = new InetSocketAddress("192.0.2.1", 53);

    private final RecordedCalls recorded = new RecordedCalls();

    @BeforeEach
    void openTheGate() {
        TestGate.open(recorded.decider("allow=192.0.2.9:53"));
    }

    @AfterEach
    void closeTheGate() {
        UdpGate.socketDone(false);
        TestGate.open(null);
    }

    @Test
    void refusesWhatTheSettingsDontAllow() throws UnknownHostException {
        final InetAddress address = InetAddress.getByName("192.0.2.1");
        assertAll(
                () -> assertThatThrownBy(() -> UdpGate.socket(REFUSED)).isInstanceOf(PortUnreachableException.class),
                () -> assertThatThrownBy(() -> UdpGate.socket(address, 53)).isInstanceOf(UncheckedIOException.class)
                        .cause().isInstanceOf(PortUnreachableException.class),
                () -> assertThatThrownBy(() -> UdpGate.socket(new DatagramPacket(new byte[1], 1, REFUSED)))
                        .isInstanceOf(PortUnreachableException.class),
                () -> assertThatThrownBy(() -> UdpGate.channel(REFUSED)).isInstanceOf(PortUnreachableException.class),
                () -> assertThat(recorded.calls()).hasSize(4));
    }

    @Test
    void decidesEachCallOnceWhicheverHooksItPasses() {
        final boolean outer = UdpGate.socket(ALLOWED);
        UdpGate.channel(ALLOWED);
        final boolean inner = UdpGate.socket(new DatagramPacket(new byte[1], 1));
        UdpGate.socketDone(inner);
        UdpGate.channel(ALLOWED);
        final int whileDecided = recorded.calls().size();
        UdpGate.socketDone(outer);
        UdpGate.channel(ALLOWED);
        assertAll(
                () -> assertThat(outer).as("nothing further out").isFalse(),
                () -> assertThat(inner).as("inside the outer call").isTrue(),
                () -> assertThat(whileDecided).as("the socket's connect alone").isEqualTo(1),
                () -> assertThat(recorded.calls()).as("the channel's own call after").hasSize(2));
    }
}
