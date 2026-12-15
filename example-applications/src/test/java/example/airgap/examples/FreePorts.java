package example.airgap.examples;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// A free port on this machine for each copied example, the same for every file copied into it, so examples that
// launch an application can run side by side.
final class FreePorts {

    private static final Map<Path, String> CHOSEN = new ConcurrentHashMap<>();

    private FreePorts() {
    }

    @SuppressFBWarnings(value = "UNENCRYPTED_SERVER_SOCKET",
            justification = "Opened on this machine only to learn a free port, and closed at once")
    static String of(final Path build) throws IOException {
        final String chosen = CHOSEN.get(build);
        if (chosen != null) {
            return chosen;
        }
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            final String port = String.valueOf(socket.getLocalPort());
            final String earlier = CHOSEN.putIfAbsent(build, port);
            return earlier == null ? port : earlier;
        }
    }
}
