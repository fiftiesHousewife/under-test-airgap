package io.github.fiftieshousewife.airgap.agent.network;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.Kind;
import io.github.fiftieshousewife.airgap.agent.Target;
import io.github.fiftieshousewife.airgap.agent.addresses.HostNames;
import io.github.fiftieshousewife.airgap.agent.addresses.JndiUrls;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.SocketAddress;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Future;
import java.util.regex.Pattern;

/**
 * Where the network hooks send their calls: host lookups, TCP, and JNDI names; UDP goes through {@link UdpGate}.
 * Each is decided by {@link Gate}, as every risky call is. Loaded by the bootstrap class loader, like {@link Gate},
 * so its methods are public.
 */
public final class NetworkGate {

    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final ThreadLocal<Boolean> OWN_NAME = new ThreadLocal<>();
    private static final int TCP_ECHO_PORT_ISREACHABLE_TRIES = 7;

    private NetworkGate() {
    }

    // A host name is being looked up; null means the machine itself.
    public static void lookup(final String host) {
        if (host != null && OWN_NAME.get() == null) {
            Gate.check(Kind.HOST_LOOKUP, Target.ofLookup(host));
        }
    }

    /** The machine is looking up its own name: lookups on this thread go ahead until it has. */
    public static void enterOwnName() {
        OWN_NAME.set(Boolean.TRUE);
    }

    /** The machine has its own name. */
    public static void leaveOwnName() {
        OWN_NAME.remove();
    }

    /**
     * Whether an address may be pinged: {@code isReachable} sends ICMP echo requests, or TCP ones to port 7.
     *
     * @param address the address to be pinged
     * @return true if refused, so the check is skipped and answers that it can't be reached
     */
    public static boolean reachability(final InetAddress address) {
        return Gate.refusal(Kind.TCP, Target.ofAddress(address, TCP_ECHO_PORT_ISREACHABLE_TRIES)) != null;
    }

    /**
     * An address's name is being looked up. Refused, the caller gets the address back as its name, as offline.
     *
     * @param address the address whose name is wanted; {@code null} is never refused
     * @return true if refused, so the lookup is skipped
     */
    public static boolean reverseLookup(final InetAddress address) {
        return address != null && Gate.refusal(Kind.HOST_LOOKUP, Target.ofReverseLookup(address)) != null;
    }

    // A TCP connection, or a connection to a Unix socket, is being made, to the address given.
    public static void tcp(final SocketAddress address) {
        Gate.check(Kind.ofConnection(address), Target.ofAddress(address));
    }

    // A socket is connecting to a SOCKS proxy, given by host and port, to reach its destination through it: the
    // proxy is what the connection reaches, and is decided as any other connection is. A host written as numbers is
    // an address; any other is a name nobody has looked up.
    public static void socksProxy(final String host, final int port) {
        tcp(HostNames.isAddressLiteral(host) ? new InetSocketAddress(host, port)
                : InetSocketAddress.createUnresolved(host, port));
    }

    // Returns what an asynchronous TCP connection to the address fails with, through its future or handler, if it's
    // refused; or null if it may go ahead
    public static Throwable tcpRefusal(final SocketAddress address) {
        return Gate.refusal(Kind.TCP, Target.ofAddress(address));
    }

    // A future that has failed, with the failure given
    public static Future<Void> failedFuture(final Throwable failure) {
        final CompletableFuture<Void> future = new CompletableFuture<>();
        future.completeExceptionally(failure);
        return future;
    }

    /**
     * A JNDI name is being looked up, bound or listed. Only URLs whose provider reaches another machine are checked;
     * names inside the JVM, such as {@code java:comp/env}, are left alone.
     *
     * @param name the name, as written
     */
    public static void jndi(final String name) {
        if (name != null && JndiUrls.reachesOtherMachines(name)) {
            Gate.check(Kind.JNDI, Target.ofJndi(name));
        }
    }

    // A JNDI context is being made from its settings, whose provider URL (a list, by spaces) names the directory.
    public static void jndiProvider(final Map<?, ?> environment) {
        final Object urls = environment == null ? null : environment.get("java.naming.provider.url");
        if (urls instanceof String) {
            for (final String url : SPACES.split(((String) urls).trim())) {
                jndi(url);
            }
        }
    }

    // HttpURLConnection is opening its server: through an HTTP proxy, its destination is checked too.
    public static void urlConnectionServer(final String host, final int port, final Proxy proxy) {
        final Target destination = ProxiedRequests.ofUrlConnection(host, port, proxy);
        if (destination != null) {
            Gate.check(Kind.TCP, destination);
        }
    }

    // The JDK's HTTP client is sending a request: through an HTTP proxy, its destination is checked too.
    public static void jdkClientRequest(final Object client, final Object request) {
        final Target destination;
        try {
            destination = ProxiedRequests.ofJdkClientRequest(client, request);
        } catch (ReflectiveOperationException | ClassCastException | IllegalArgumentException unreadable) {
            // A client this JDK's API doesn't describe: its connects are still checked by the socket hooks.
            return;
        }
        if (destination != null) {
            Gate.check(Kind.TCP, destination);
        }
    }

}
