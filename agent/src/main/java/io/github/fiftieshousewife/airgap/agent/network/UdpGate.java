package io.github.fiftieshousewife.airgap.agent.network;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.Kind;
import io.github.fiftieshousewife.airgap.agent.Target;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.net.SocketAddress;

/**
 * Where the UDP hooks send their calls. A {@code DatagramSocket}'s connect or send is decided where it's called; from
 * JDK 15 the socket passes it on to a datagram channel, whose own hooks then leave it alone, so each call is decided
 * and reported once. A channel's connect or send, made through the channel or the socket it hands out, is decided by
 * the channel's hooks. Loaded by the bootstrap class loader, like {@link Gate}, so its methods are public.
 */
public final class UdpGate {

    private static final ThreadLocal<Boolean> SOCKET_DECIDED = new ThreadLocal<>();

    private UdpGate() {
    }

    /**
     * A {@code DatagramSocket} is being connected to the address given.
     *
     * @return whether a call further out on this thread had already been decided, for {@link #socketDone}
     */
    public static boolean socket(final SocketAddress address) {
        Gate.check(Kind.UDP, Target.ofAddress(address));
        return decided();
    }

    private static boolean decided() {
        final boolean before = SOCKET_DECIDED.get() != null;
        SOCKET_DECIDED.set(Boolean.TRUE);
        return before;
    }

    /**
     * A {@code DatagramSocket} is being connected to an address and port.
     *
     * @return whether a call further out on this thread had already been decided, for {@link #socketDone}
     */
    public static boolean socket(final InetAddress address, final int port) {
        final Throwable refusal = Gate.refusal(Kind.UDP, Target.ofAddress(address, port));
        if (refusal instanceof IOException) {
            // This connect declares no checked exception; from JDK 14 the JDK's own failure is this one.
            throw new UncheckedIOException((IOException) refusal);
        }
        return decided();
    }

    /**
     * A packet is being sent; one without an address goes where its socket is connected, already decided.
     *
     * @return whether a call further out on this thread had already been decided, for {@link #socketDone}
     */
    public static boolean socket(final DatagramPacket packet) {
        if (packet != null && packet.getAddress() != null) {
            Gate.check(Kind.UDP, Target.ofAddress(packet.getAddress(), packet.getPort()));
        }
        return decided();
    }

    /**
     * The {@code DatagramSocket}'s connect or send has returned or failed: the thread goes back to how it was, so a
     * subclass's send calling its parent's leaves the outer call still decided.
     *
     * @param decidedBefore what the call's start returned
     */
    public static void socketDone(final boolean decidedBefore) {
        if (!decidedBefore) {
            SOCKET_DECIDED.remove();
        }
    }

    /** A datagram channel is being connected, or sending, to the address given, unless its socket decided it. */
    public static void channel(final SocketAddress address) {
        if (SOCKET_DECIDED.get() == null) {
            Gate.check(Kind.UDP, Target.ofAddress(address));
        }
    }
}
