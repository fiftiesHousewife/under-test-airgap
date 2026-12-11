package example.airgap;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.net.ProtocolFamily;
import java.net.SocketAddress;
import java.net.StandardProtocolFamily;
import java.nio.channels.SocketChannel;

// Connections to Unix domain sockets, which the JDK makes from Java 16. These tests are compiled for Java 8, so they
// reach them by reflection.
final class UnixSocketCalls {

    static final String REFUSED = "refused by the airgap agent";

    private UnixSocketCalls() {
    }

    static void assumeTheJdkHasThem() {
        boolean has;
        try {
            Class.forName("java.net.UnixDomainSocketAddress");
            has = true;
        } catch (ClassNotFoundException beforeJava16) {
            has = false;
        }
        assumeTrue(has, "Unix domain sockets came in Java 16");
    }

    // Connects to the socket at a path, throwing what the connect throws.
    static void connect(final String path) throws IOException, ReflectiveOperationException {
        final SocketAddress address = (SocketAddress) Class.forName("java.net.UnixDomainSocketAddress")
                .getMethod("of", String.class).invoke(null, path);
        final ProtocolFamily unix = StandardProtocolFamily.valueOf("UNIX");
        try (SocketChannel channel = (SocketChannel) SocketChannel.class.getMethod("open", ProtocolFamily.class)
                .invoke(null, unix)) {
            channel.connect(address);
        } catch (InvocationTargetException wrapped) {
            final Throwable cause = wrapped.getCause();
            throw cause instanceof IOException ? (IOException) cause : new IOException(wrapped);
        }
    }
}
