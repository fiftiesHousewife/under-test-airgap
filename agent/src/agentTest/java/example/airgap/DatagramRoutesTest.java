package example.airgap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agent.Refusals;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.nio.channels.DatagramChannel;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

// UDP calls are decided however they're made, and once each. The socket a datagram channel hands out connects and
// sends past DatagramSocket's own methods: from JDK 15 its connect goes straight to the channel's inner connect. And
// from JDK 15 a DatagramSocket passes its calls on to a channel, whose hooks must not decide them a second time. The
// ports 2 to 4 on the machine itself are nobody's in this JVM: another program's, so allowed and reported.
@Timeout(value = 10, unit = TimeUnit.SECONDS)
class DatagramRoutesTest {

    private static final InetSocketAddress DNS_PORT = new InetSocketAddress("192.0.2.1", 53);
    private static final InetAddress LOOPBACK = InetAddress.getLoopbackAddress();
    private static final InetAddress SECOND_DOCUMENTATION_ADDRESS = documentationAddress();

    private static final int CONNECTED_BY_ADDRESS = 2;
    private static final int CONNECTED_BY_HOST_AND_PORT = 3;
    private static final int SENT_TO = 4;

    private static InetAddress documentationAddress() {
        try {
            return InetAddress.getByAddress(new byte[] {(byte) 192, 0, 2, 2});
        } catch (UnknownHostException never) {
            throw new IllegalStateException(never);
        }
    }

    private static List<String> linesAbout(final int port) throws IOException {
        return ReportLines.matching(line -> line.contains("\"target\":\"localhost:" + port + "\"")
                || line.contains("\"target\":\"127.0.0.1:" + port + "\""));
    }

    @Test
    void refusesCallsThroughTheSocketADatagramChannelHandsOut() {
        assertAll(
                () -> assertThatThrownBy(() -> {
                    try (DatagramChannel channel = DatagramChannel.open()) {
                        channel.socket().connect(DNS_PORT);
                    }
                }).isInstanceOf(SocketException.class).hasMessageContaining(Refusals.REFUSED),
                () -> assertThatThrownBy(() -> {
                    try (DatagramChannel channel = DatagramChannel.open()) {
                        channel.socket().send(new DatagramPacket(new byte[1], 1, DNS_PORT));
                    }
                }).isInstanceOf(SocketException.class).hasMessageContaining(Refusals.REFUSED));
    }

    // Until JDK 15 this connect swallows its own failure, as DatagramSocket's did: refused, the socket is unconnected.
    @Test
    void refusesConnectingTheChannelsSocketByAddressAndPort() throws IOException {
        try (DatagramChannel channel = DatagramChannel.open()) {
            final Throwable thrown = catchThrowable(() -> channel.socket().connect(SECOND_DOCUMENTATION_ADDRESS, 53));
            assertAll(
                    () -> assertThat(channel.isConnected()).isFalse(),
                    () -> assertThat(thrown).satisfiesAnyOf(none -> assertThat(none).isNull(),
                            refused -> assertThat(refused).hasStackTraceContaining(Refusals.REFUSED)),
                    () -> assertThat(ReportLines.aboutExactly("192.0.2.2:53"))
                            .anyMatch(line -> line.contains("\"outcome\":\"refused\"")));
        }
    }

    @Test
    void reportsADatagramSocketsConnectOnce() throws IOException {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.connect(new InetSocketAddress(LOOPBACK, CONNECTED_BY_ADDRESS));
        }
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.connect(LOOPBACK, CONNECTED_BY_HOST_AND_PORT);
        }
        assertAll(
                () -> assertThat(linesAbout(CONNECTED_BY_ADDRESS)).hasSize(1),
                () -> assertThat(linesAbout(CONNECTED_BY_HOST_AND_PORT)).hasSize(1));
    }

    @Test
    void reportsADatagramSocketsPacketOnce() throws IOException {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.send(new DatagramPacket(new byte[1], 1, LOOPBACK, SENT_TO));
        }
        assertThat(linesAbout(SENT_TO)).hasSize(1);
    }
}
