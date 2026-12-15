package io.github.fiftieshousewife.airgap.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agent.addresses.UnixSockets;
import java.io.IOException;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.List;
import org.junit.jupiter.api.Test;

// A connection to a Unix socket reaches another program on the machine, and is recorded; a container engine's socket
// is refused unless allowed, as another machine is, since its daemon pulls images and runs containers.
class UnixSocketTest {

    private final RecordedCalls recorded = new RecordedCalls();

    @Test
    void refusesAContainerEnginesSocketUnlessAllowedAndRecordsOtherUnixSockets() throws IOException {
        final Target docker = Target.ofAddress(UnixSocketAddresses.of("/var/run/docker.sock"));
        final Target podman = Target.ofAddress(UnixSocketAddresses.of("/run/user/501/podman/podman.sock"));
        final Target other = Target.ofAddress(UnixSocketAddresses.of("/tmp/app.sock"));
        final Decider refusing = recorded.decider("mode=refuse");
        final Decider allowing = recorded.decider("allow=unix:docker.sock");

        assertAll(
                () -> assertThat(refusing.decide(Kind.UNIX_SOCKET, docker, CallContext.NONE))
                        .isInstanceOf(ConnectException.class).hasMessage("/var/run/docker.sock: " + Refusals.REFUSED),
                () -> assertThat(refusing.decide(Kind.UNIX_SOCKET, podman, CallContext.NONE)).isNotNull(),
                () -> assertThat(refusing.decide(Kind.UNIX_SOCKET, other, CallContext.NONE)).isNull(),
                () -> assertThat(allowing.decide(Kind.UNIX_SOCKET, docker, CallContext.NONE)).isNull(),
                () -> assertThat(recorded.calls()).extracting(Call::getAllowedBy)
                        .containsExactly(null, null, "this-machine", "settings"),
                () -> assertThat(recorded.calls()).extracting(Call::getKind).containsOnly(Kind.UNIX_SOCKET),
                () -> assertThat(recorded.schemaProblems()).isEmpty());
    }

    @Test
    void matchesUnixSocketEntriesByFileNameOrPathOnly() {
        final Allowlist allowlist = new Allowlist(List.of("unix:/var/run/*.sock", "unix:app.sock", "docker.sock"));

        assertAll(
                () -> assertThat(allowlist.allows(Kind.UNIX_SOCKET, unix("/var/run/docker.sock"))).isTrue(),
                () -> assertThat(allowlist.allows(Kind.UNIX_SOCKET, unix("/tmp/APP.sock"))).isTrue(),
                () -> assertThat(allowlist.allows(Kind.UNIX_SOCKET, unix("/run/docker.sock")))
                        .as("a host entry").isFalse(),
                () -> assertThat(allowlist.allows(Kind.TCP, Target.ofAddress(
                        InetSocketAddress.createUnresolved("app.sock", 1)))).as("a unix entry").isFalse(),
                () -> assertThat(UnixSockets.isContainerEngine("C:\\Users\\me\\docker.sock")).isTrue(),
                () -> assertThat(UnixSockets.isContainerEngine("/run/containerd.sock")).isFalse());
    }

    private static Target unix(final String path) {
        return Target.ofAddress(UnixSocketAddresses.of(path));
    }

    @Test
    void namesTheKindOfAConnectionByItsAddress() {
        assertAll(
                () -> assertThat(Kind.ofConnection(new InetSocketAddress(InetAddress.getLoopbackAddress(), 1)))
                        .isEqualTo(Kind.TCP),
                () -> assertThat(Kind.ofConnection(null)).isEqualTo(Kind.TCP),
                () -> assertThat(Kind.ofConnection(UnixSocketAddresses.of("/tmp/app.sock")))
                        .isEqualTo(Kind.UNIX_SOCKET));
    }
}
