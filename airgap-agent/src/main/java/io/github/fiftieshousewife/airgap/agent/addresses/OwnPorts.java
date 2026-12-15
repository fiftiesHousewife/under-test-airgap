package io.github.fiftieshousewife.airgap.agent.addresses;

import java.io.IOException;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.SocketAddress;
import java.nio.channels.NetworkChannel;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The ports this JVM's own sockets are bound to: its servers, such as a test's embedded web server, and its UDP
 * sockets. A connection on the machine itself to one of them stays inside the JVM; to any other port it reaches
 * another program, which may pass it on to another machine. A port is kept once noted, even after its socket closes.
 * Loaded by the bootstrap class loader, like the gates, since the bind hooks call it.
 */
public final class OwnPorts {

    private static final Set<Integer> PORTS = ConcurrentHashMap.newKeySet();

    private OwnPorts() {
    }

    /**
     * A socket or channel has just been bound: its port is noted. Anything else, or a channel bound to a Unix socket,
     * is ignored.
     *
     * @param bound a {@link ServerSocket}, {@link DatagramSocket} or {@link NetworkChannel}
     */
    public static void noteBound(final Object bound) {
        if (bound instanceof ServerSocket) {
            note(((ServerSocket) bound).getLocalPort());
        } else if (bound instanceof DatagramSocket) {
            note(((DatagramSocket) bound).getLocalPort());
        } else if (bound instanceof NetworkChannel) {
            note(portOf((NetworkChannel) bound));
        }
    }

    private static int portOf(final NetworkChannel channel) {
        try {
            final SocketAddress local = channel.getLocalAddress();
            return local instanceof InetSocketAddress ? ((InetSocketAddress) local).getPort() : -1;
        } catch (IOException closed) {
            return -1;
        }
    }

    private static void note(final int port) {
        if (port > 0) {
            PORTS.add(port);
        }
    }

    /**
     * @param port a port on the machine itself
     * @return whether one of this JVM's own sockets has been bound to it
     */
    public static boolean isOwn(final int port) {
        return PORTS.contains(port);
    }
}
