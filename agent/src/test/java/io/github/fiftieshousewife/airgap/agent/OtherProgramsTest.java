package io.github.fiftieshousewife.airgap.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.addresses.OwnPorts;
import java.io.IOException;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.channels.ServerSocketChannel;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

// A connection on the machine itself to a port none of this JVM's sockets is bound to reaches another program, such as
// a tunnel or a local proxy that may pass it on: it's allowed, and always recorded.
@SuppressFBWarnings(value = "UNENCRYPTED_SERVER_SOCKET", justification = "Bound to loopback, and nothing connects")
class OtherProgramsTest {

    private static final int NOBODYS_PORT = 1;

    private final RecordedCalls recorded = new RecordedCalls();

    private Decider decider(final String settings) {
        return recorded.decider(settings);
    }

    private static Target loopback(final int port) {
        return Target.ofAddress(new InetSocketAddress(InetAddress.getLoopbackAddress(), port));
    }

    @Test
    void allowsAndRecordsAnotherProgramOnTheMachineEvenWhenRefusing() throws IOException {
        final Throwable refusal = decider("mode=refuse").decide(Kind.TCP, loopback(NOBODYS_PORT), CallContext.NONE);

        assertAll(
                () -> assertThat(refusal).isNull(),
                () -> assertThat(recorded.calls()).extracting(Call::getOutcome).containsExactly("allowed"),
                () -> assertThat(recorded.calls()).extracting(Call::getAllowedBy).containsExactly("this-machine"),
                () -> assertThat(recorded.schemaProblems()).isEmpty());
    }

    @Test
    void namesTheSettingsOrTheTestWhenTheyAllowAnotherProgram() {
        final Decider decider = decider("allow=localhost:" + NOBODYS_PORT);
        final CallContext test = new CallContext("OrdersTest.places", new Allowlist(List.of("unix:other.sock")));

        decider.decide(Kind.TCP, loopback(NOBODYS_PORT), CallContext.NONE);
        decider.decide(Kind.UNIX_SOCKET, Target.ofAddress(UnixSocketAddresses.of("/run/other.sock")), test);

        assertThat(recorded.calls()).extracting(Call::getAllowedBy).containsExactly("settings", "test");
    }

    // Binds a server socket, a UDP socket and a server channel on loopback, notes each, and gives their ports.
    private static int[] ownPorts() throws IOException {
        try (ServerSocket serverSocket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
             DatagramSocket datagramSocket = new DatagramSocket(0, InetAddress.getLoopbackAddress());
             ServerSocketChannel serverChannel = ServerSocketChannel.open()) {
            serverChannel.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
            Arrays.asList(serverSocket, datagramSocket, serverChannel, "not a socket").forEach(OwnPorts::noteBound);
            return new int[] {serverSocket.getLocalPort(), datagramSocket.getLocalPort(),
                serverChannel.socket().getLocalPort()};
        }
    }

    @Test
    void leavesConnectionsToThisJvmsOwnSocketsUnrecorded() throws IOException {
        final Decider decider = decider("mode=refuse");
        final int[] own = ownPorts();

        assertAll(
                () -> assertThat(decider.decide(Kind.TCP, loopback(own[0]), CallContext.NONE)).isNull(),
                () -> assertThat(decider.decide(Kind.UDP, loopback(own[1]), CallContext.NONE)).isNull(),
                () -> assertThat(decider.decide(Kind.TCP, loopback(own[2]), CallContext.NONE)).isNull(),
                () -> assertThat(recorded.calls()).isEmpty(),
                () -> assertThat(OwnPorts.isOwn(0)).as("an unbound socket's port").isFalse());
    }

    @Test
    void ignoresAClosedChannelsAndAnUnboundSocketsPort() throws IOException {
        final ServerSocketChannel closed = ServerSocketChannel.open();
        closed.close();
        try (ServerSocket unbound = new ServerSocket()) {
            OwnPorts.noteBound(closed);
            OwnPorts.noteBound(unbound);
        }

        assertThat(OwnPorts.isOwn(-1)).isFalse();
    }

    @Test
    void leavesTheBuildToolsOwnConnectionsUnrecorded() {
        final StackTraceElement[] gradle = {
            new StackTraceElement("sun.nio.ch.SocketChannelImpl", "connect", null, 1),
            new StackTraceElement("io.github.fiftieshousewife.airgap.agent.Gate", "check", null, 1),
            new StackTraceElement("org.gradle.internal.remote.internal.inet.TcpOutgoingConnector", "connect", null, 1),
            new StackTraceElement("example.OrdersTest", "places", null, 1)};
        final StackTraceElement[] project = {
            new StackTraceElement("java.net.Socket", "connect", null, 1),
            new StackTraceElement("org.postgresql.core.PGStream", "<init>", null, 1),
            new StackTraceElement("org.gradle.process.internal.worker.GradleWorkerMain", "main", null, 1)};
        final StackTraceElement[] jdkOnly = {new StackTraceElement("java.net.Socket", "connect", null, 1)};

        assertAll(
                () -> assertThat(BuildTools.madeTheCall("test", gradle)).isTrue(),
                () -> assertThat(BuildTools.madeTheCall("test", project)).isFalse(),
                () -> assertThat(BuildTools.madeTheCall("test", jdkOnly)).isFalse());
    }
}
