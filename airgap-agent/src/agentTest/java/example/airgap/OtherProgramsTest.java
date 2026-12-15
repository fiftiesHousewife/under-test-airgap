package example.airgap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.net.ConnectException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.channels.AsynchronousServerSocketChannel;
import java.nio.channels.DatagramChannel;
import java.nio.channels.ServerSocketChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

// On the machine itself, a connection to a port one of this JVM's own sockets is bound to stays inside the JVM and
// isn't reported, through each of the bind hooks; a connection to any other port reaches another program, which may
// pass it on to another machine, so it's allowed and reported. The build tool's connections to its own processes
// aren't reported.
@Timeout(value = 10, unit = TimeUnit.SECONDS)
@SuppressFBWarnings(value = {"UNENCRYPTED_SOCKET", "UNENCRYPTED_SERVER_SOCKET"},
        justification = "The only connections made are to the machine itself")
class OtherProgramsTest {

    private static final InetAddress LOOPBACK = InetAddress.getLoopbackAddress();
    private static final int NOBODYS_PORT = 1;

    private static List<String> linesAbout(final int port) throws IOException {
        return ReportLines.matching(line -> line.contains("\"target\":\"localhost:" + port + "\"")
                || line.contains("\"target\":\"127.0.0.1:" + port + "\""));
    }

    private static void connectTo(final int port) throws IOException {
        try (Socket client = new Socket()) {
            client.connect(new InetSocketAddress(LOOPBACK, port), 1000);
        }
    }

    private static void sendTo(final int port) throws IOException {
        try (DatagramSocket sender = new DatagramSocket(0, LOOPBACK)) {
            sender.send(new DatagramPacket(new byte[1], 1, LOOPBACK, port));
        }
    }

    @Test
    void leavesConnectionsToItsOwnServerSocketUnreported() throws IOException {
        final int port;
        try (ServerSocket server = new ServerSocket(0, 1, LOOPBACK)) {
            port = server.getLocalPort();
            connectTo(port);
        }
        assertThat(linesAbout(port)).isEmpty();
    }

    @Test
    void leavesConnectionsToItsOwnServerChannelUnreported() throws IOException {
        final int port;
        try (ServerSocketChannel server = ServerSocketChannel.open()) {
            server.bind(new InetSocketAddress(LOOPBACK, 0));
            port = server.socket().getLocalPort();
            connectTo(port);
        }
        assertThat(linesAbout(port)).isEmpty();
    }

    @Test
    void leavesConnectionsToItsOwnAsynchronousServerChannelUnreported() throws IOException {
        final int port;
        try (AsynchronousServerSocketChannel server = AsynchronousServerSocketChannel.open()) {
            server.bind(new InetSocketAddress(LOOPBACK, 0));
            port = ((InetSocketAddress) server.getLocalAddress()).getPort();
            connectTo(port);
        }
        assertThat(linesAbout(port)).isEmpty();
    }

    @Test
    void leavesPacketsToItsOwnUdpSocketUnreported() throws IOException {
        final int port;
        try (DatagramSocket socket = new DatagramSocket(null)) {
            socket.bind(new InetSocketAddress(LOOPBACK, 0));
            port = socket.getLocalPort();
            sendTo(port);
        }
        assertThat(linesAbout(port)).isEmpty();
    }

    @Test
    void leavesPacketsToItsOwnUdpChannelUnreported() throws IOException {
        final int port;
        try (DatagramChannel channel = DatagramChannel.open(); DatagramChannel sender = DatagramChannel.open()) {
            channel.bind(new InetSocketAddress(LOOPBACK, 0));
            port = channel.socket().getLocalPort();
            sender.send(ByteBuffer.wrap(new byte[1]), new InetSocketAddress(LOOPBACK, port));
        }
        assertThat(linesAbout(port)).isEmpty();
    }

    @Test
    void reportsConnectionsAndPacketsToAnotherProgramAsAllowedByTheMachine() throws IOException {
        final Throwable connecting = catchThrowable(() -> connectTo(NOBODYS_PORT));
        sendTo(NOBODYS_PORT);

        assertAll(
                () -> assertThat(connecting).as("nothing listens there").isInstanceOf(ConnectException.class)
                        .hasMessageNotContaining(UnixSocketCalls.REFUSED),
                () -> assertThat(linesAbout(NOBODYS_PORT)).hasSizeGreaterThanOrEqualTo(2)
                        .allMatch(line -> line.contains("\"outcome\":\"allowed\"")
                                && line.contains("\"allowed_by\":\"this-machine\"")
                                && line.contains("OtherProgramsTest.")));
    }

    // The Gradle test worker running these tests connected to the Gradle daemon that started it, before they ran.
    @Test
    void leavesTheBuildToolsOwnConnectionsUnreported() throws IOException {
        assertThat(ReportLines.matching(line -> line.contains("\"allowed_by\":\"this-machine\"")
                && line.contains("org.gradle."))).isEmpty();
    }

    @Test
    void refusesDockersSocketAndReportsOtherUnixSockets() throws IOException, ReflectiveOperationException {
        UnixSocketCalls.assumeTheJdkHasThem();
        final Path folder = Files.createTempDirectory("airgap-sockets");
        final String docker = folder.resolve("docker.sock").toString();
        final String other = folder.resolve("app.sock").toString();

        assertAll(
                () -> assertThatThrownBy(() -> UnixSocketCalls.connect(docker)).isInstanceOf(ConnectException.class)
                        .hasMessage(docker + ": " + UnixSocketCalls.REFUSED),
                () -> assertThatThrownBy(() -> UnixSocketCalls.connect(other)).as("the socket isn't there")
                        .isInstanceOf(IOException.class).hasMessageNotContaining(UnixSocketCalls.REFUSED),
                () -> assertThat(ReportLines.aboutExactly(docker)).singleElement().asString()
                        .contains("\"kind\":\"unix-socket\"", "\"outcome\":\"refused\""),
                () -> assertThat(ReportLines.aboutExactly(other)).singleElement().asString()
                        .contains("\"kind\":\"unix-socket\"", "\"allowed_by\":\"this-machine\""));
    }
}
