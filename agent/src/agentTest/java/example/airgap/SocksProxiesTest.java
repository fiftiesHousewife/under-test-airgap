package example.airgap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.Refusals;
import java.io.IOException;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.Socket;
import java.net.SocketException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.parallel.ResourceLock;

// A socket that goes through a SOCKS proxy connects to the proxy, not to its destination, so the proxy is decided as
// any connection is: a proxy on another machine is refused, and named, even when the destination is the machine
// itself. That holds for a proxy given to the socket and for one the system's proxy selector picks.
@Timeout(value = 10, unit = TimeUnit.SECONDS)
@SuppressFBWarnings(value = "UNENCRYPTED_SOCKET", justification = "Plain connections are what the agent must refuse")
class SocksProxiesTest {

    private static final String REMOTE = "192.0.2.1";
    private static final InetSocketAddress ON_THIS_MACHINE = new InetSocketAddress("localhost", 5432);

    private static Socket through(final int proxyPort) {
        return new Socket(new Proxy(Proxy.Type.SOCKS, new InetSocketAddress(REMOTE, proxyPort)));
    }

    @Test
    void refusesAProxyOnAnotherMachineForADestinationOnThisOne() {
        assertAll(
                () -> assertThatThrownBy(() -> {
                    try (Socket socket = through(1080)) {
                        socket.connect(ON_THIS_MACHINE, 1000);
                    }
                }).isInstanceOf(SocketException.class).hasMessageContaining(Refusals.REFUSED),
                () -> assertThat(ReportLines.aboutExactly(REMOTE + ":1080"))
                        .anyMatch(line -> line.contains("\"outcome\":\"refused\"")));
    }

    @Test
    void refusesAProxyForADestinationNobodyLookedUp() {
        assertThatThrownBy(() -> {
            try (Socket socket = through(1081)) {
                socket.connect(InetSocketAddress.createUnresolved("localhost", 5432), 1000);
            }
        }).isInstanceOf(SocketException.class).hasMessageContaining(REMOTE + ":1081: " + Refusals.REFUSED);
    }

    @Test
    void refusesAProxyGivenByName() {
        final String proxy = "socks.example.invalid";
        assertAll(
                () -> assertThatThrownBy(() -> {
                    try (Socket socket = new Socket(new Proxy(Proxy.Type.SOCKS,
                            InetSocketAddress.createUnresolved(proxy, 1080)))) {
                        socket.connect(ON_THIS_MACHINE, 1000);
                    }
                }).isInstanceOf(SocketException.class).hasMessageContaining(Refusals.REFUSED),
                () -> assertThat(ReportLines.aboutExactly(proxy + ":1080"))
                        .anyMatch(line -> line.contains("\"outcome\":\"refused\"")));
    }

    // A proxy on the machine itself is another program, allowed; the destination behind it is decided as ever.
    @Test
    void refusesADestinationOnAnotherMachineBeforeAProxyOnThisOneIsReached() throws IOException {
        try (StandInProxy proxy = new StandInProxy()) {
            assertAll(
                    () -> assertThatThrownBy(() -> {
                        try (Socket socket = new Socket(new Proxy(Proxy.Type.SOCKS, proxy.address()))) {
                            socket.connect(new InetSocketAddress(REMOTE, 5432), 1000);
                        }
                    }).isInstanceOf(ConnectException.class).hasMessageContaining(Refusals.REFUSED),
                    () -> assertThat(proxy.connections()).isZero());
        }
    }

    @Test
    @ResourceLock("java.net.ProxySelector")
    void refusesTheProxyTheSystemsSelectorPicks() {
        final ProxySelector before = ProxySelector.getDefault();
        ProxySelector.setDefault(
                new FixedProxySelector(new Proxy(Proxy.Type.SOCKS, new InetSocketAddress(REMOTE, 1082))));
        try {
            assertThatThrownBy(() -> {
                try (Socket socket = new Socket()) {
                    socket.connect(ON_THIS_MACHINE, 1000);
                }
            }).isInstanceOf(SocketException.class).hasMessageContaining(REMOTE + ":1082: " + Refusals.REFUSED);
        } finally {
            ProxySelector.setDefault(before);
        }
    }
}
