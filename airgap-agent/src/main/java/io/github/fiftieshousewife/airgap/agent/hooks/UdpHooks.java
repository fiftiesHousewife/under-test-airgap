package io.github.fiftieshousewife.airgap.agent.hooks;

import static net.bytebuddy.matcher.ElementMatchers.named;
import static net.bytebuddy.matcher.ElementMatchers.takesArguments;

import io.github.fiftieshousewife.airgap.agent.network.advice.BindAdvice;
import io.github.fiftieshousewife.airgap.agent.network.advice.UdpAddressAdvice;
import io.github.fiftieshousewife.airgap.agent.network.advice.UdpAdvice;
import io.github.fiftieshousewife.airgap.agent.network.advice.UdpChannelConnectAdvice;
import io.github.fiftieshousewife.airgap.agent.network.advice.UdpChannelSendAdvice;
import io.github.fiftieshousewife.airgap.agent.network.advice.UdpPacketAdvice;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.net.SocketAddress;
import java.nio.ByteBuffer;

/**
 * Hooks where a UDP socket or channel connects, sends or is bound.
 *
 * <ul>
 * <li>{@code SOCKET_CONNECT}, {@code SOCKET_CONNECT_ADDRESS}: {@code DatagramSocket.connect(SocketAddress)} and
 * {@code DatagramSocket.connect(InetAddress, int)}.</li>
 * <li>{@code SOCKET_SEND}: {@code DatagramSocket.send}, for packets that carry their own address.</li>
 * <li>{@code MULTICAST_SEND}: {@code MulticastSocket.send} with a time-to-live, which doesn't go through
 * {@code DatagramSocket.send}.</li>
 * <li>{@code CHANNEL_CONNECT}: {@code DatagramChannel.connect}, which also carries the JDK's own DNS client on newer
 * JDKs. From JDK 15 the package-private {@code connect(SocketAddress, boolean)}, which the public one calls and the
 * socket a channel hands out ({@code DatagramChannel.socket()}) calls directly, past both public connects.</li>
 * <li>{@code CHANNEL_SEND}: {@code DatagramChannel.send}.</li>
 * <li>{@code SOCKET_BIND}, {@code CHANNEL_BIND}: where a UDP socket or channel is bound, which note its port as this
 * JVM's own, as the TCP server binds do. They refuse nothing.</li>
 * </ul>
 *
 * <p>From JDK 15 a {@code DatagramSocket} passes its connects and sends on to a datagram channel: what the socket's
 * hooks decided, the channel's leave alone (see {@link io.github.fiftieshousewife.airgap.agent.network.UdpGate}).</p>
 */
public final class UdpHooks {

    public static final HookSpec SOCKET_CONNECT = new HookSpec("java.net.DatagramSocket",
            named("connect").and(takesArguments(SocketAddress.class)), UdpAdvice.class);
    public static final HookSpec SOCKET_CONNECT_ADDRESS = new HookSpec("java.net.DatagramSocket",
            named("connect").and(takesArguments(InetAddress.class, int.class)), UdpAddressAdvice.class);
    public static final HookSpec SOCKET_SEND = new HookSpec("java.net.DatagramSocket",
            named("send").and(takesArguments(DatagramPacket.class)), UdpPacketAdvice.class);
    public static final HookSpec MULTICAST_SEND = new HookSpec("java.net.MulticastSocket",
            named("send").and(takesArguments(DatagramPacket.class, byte.class)), UdpPacketAdvice.class);
    public static final HookSpec CHANNEL_CONNECT = new HookSpec("sun.nio.ch.DatagramChannelImpl",
            HookMethods.datagramChannelConnect(), UdpChannelConnectAdvice.class);
    public static final HookSpec CHANNEL_SEND = new HookSpec("sun.nio.ch.DatagramChannelImpl",
            named("send").and(takesArguments(ByteBuffer.class, SocketAddress.class)), UdpChannelSendAdvice.class);

    public static final HookSpec SOCKET_BIND = new HookSpec("java.net.DatagramSocket",
            named("bind").and(takesArguments(SocketAddress.class)), BindAdvice.class);
    public static final HookSpec CHANNEL_BIND = new HookSpec("sun.nio.ch.DatagramChannelImpl",
            named("bind").and(takesArguments(SocketAddress.class)), BindAdvice.class);

    private UdpHooks() {
    }
}
