package example.airgap;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.channels.SocketChannel;

// A program that connects to a server on the machine itself, as a service run against local stand-ins does: run in a
// JVM of its own by LogModeTest, with the agent in log mode.
@SuppressFBWarnings(value = "UNENCRYPTED_SERVER_SOCKET",
        justification = "The only connection made is to the machine itself")
public final class LoopbackCall {

    private LoopbackCall() {
    }

    /**
     * @param arguments none
     * @throws IOException if the connection fails
     */
    public static void main(final String[] arguments) throws IOException {
        final InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket server = new ServerSocket(0, 1, loopback);
             SocketChannel client = SocketChannel.open(new InetSocketAddress(loopback, server.getLocalPort()))) {
            if (!client.finishConnect()) {
                throw new IOException("not connected");
            }
        }
    }
}
