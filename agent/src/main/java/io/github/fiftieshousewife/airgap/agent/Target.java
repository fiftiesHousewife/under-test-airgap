package io.github.fiftieshousewife.airgap.agent;

import io.github.fiftieshousewife.airgap.agent.addresses.HostNames;
import io.github.fiftieshousewife.airgap.agent.addresses.JndiUrls;
import io.github.fiftieshousewife.airgap.agent.addresses.OwnPorts;
import io.github.fiftieshousewife.airgap.agent.addresses.UnixSockets;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;

/**
 * What a risky call tried to reach, worked out without any lookup. Its name (host or address, program, library,
 * socket's path, exit or Rendezvous service) is what the allowlist matches. It is inside this JVM (local), another
 * program on the machine (a port no socket here is bound to, see {@link OwnPorts}, or a Unix socket), another machine
 * (remote), or a name nobody looked up (unresolved), with a port (-1 for none), an HTTP proxy, and a detail.
 */
@Builder(access = AccessLevel.PRIVATE)
public final class Target {

    private static final int NO_PORT = JndiUrls.NO_PORT;

    private enum Reach { LOCAL, MACHINE, REMOTE, UNRESOLVED }

    @Getter
    private final String name;
    @Getter(AccessLevel.PACKAGE)
    @Builder.Default
    private final int port = NO_PORT;
    private final Reach reach;
    private final String shownInReport;
    @Getter
    private final String proxy;
    @Getter
    private final String detail;

    private static Target of(final String name, final int port, final Reach reach) {
        return builder().name(name).port(port).reach(reach).build();
    }

    private static Reach localOrRemote(final boolean local) {
        return local ? Reach.LOCAL : Reach.REMOTE;
    }

    // The target for a host name being looked up; the machine itself, or an address written as numbers, is local
    public static Target ofLookup(final String host) {
        return of(host, NO_PORT, localOrRemote(HostNames.isLocalName(host) || HostNames.isAddressLiteral(host)));
    }

    // Where a connection or packet is going; a Unix socket is another program, or remote if it's Docker's
    public static Target ofAddress(final SocketAddress address) {
        if (address instanceof InetSocketAddress) {
            return ofInternet((InetSocketAddress) address);
        }
        final String path = String.valueOf(address);
        return address == null ? of("(none)", NO_PORT, Reach.LOCAL)
                : of(path, NO_PORT, UnixSockets.isContainerEngine(path) ? Reach.REMOTE : Reach.MACHINE);
    }

    private static Target ofInternet(final InetSocketAddress internet) {
        final String host = internet.getHostString();
        final int port = internet.getPort();
        if (internet.isUnresolved()) {
            return of(host, port, HostNames.isLocalName(host) ? Reach.LOCAL : Reach.UNRESOLVED);
        }
        if (!HostNames.isOnTheMachine(internet.getAddress())) {
            return of(host, port, Reach.REMOTE);
        }
        return of(host, port, OwnPorts.isOwn(port) ? Reach.LOCAL : Reach.MACHINE);
    }

    // Where a connection or packet is going, as an address (or null for none) and a port
    public static Target ofAddress(final InetAddress address, final int port) {
        return address == null ? of("(none)", port, Reach.LOCAL) : ofAddress(new InetSocketAddress(address, port));
    }

    // The target for a host and port reached through an HTTP proxy, given as host:port, which the report names
    public static Target ofProxiedRequest(final String host, final int port, final String proxy) {
        return builder().name(host).port(port).reach(HostNames.isLocalName(host) ? Reach.LOCAL : Reach.UNRESOLVED)
                .proxy(proxy).build();
    }

    // The target for a program being started, named by the first of its command and arguments
    public static Target ofCommand(final List<String> command) {
        return builder().name(command.isEmpty() ? "" : command.get(0)).reach(Reach.REMOTE)
                .detail(String.join(" ", command)).build();
    }

    // The target for a TIBCO Rendezvous transport, send or listener, named by the service a tibrv: entry matches
    public static Target ofRendezvous(final String service, final String shown, final String detail) {
        return builder().name(service).reach(Reach.REMOTE).shownInReport(shown).detail(detail).build();
    }

    // The target for a JNDI URL looked up, judged by its host, shown without user name or password (see JndiUrls)
    public static Target ofJndi(final String url) {
        final String authority = JndiUrls.authority(url);
        return builder().name(JndiUrls.hostOf(authority)).port(JndiUrls.portOf(authority))
                .reach(localOrRemote(JndiUrls.isLocal(url))).shownInReport(JndiUrls.withoutUserInfo(url)).build();
    }

    // The target for an address whose name is being looked up, by the address; the machine's own addresses are local
    public static Target ofReverseLookup(final InetAddress address) {
        return of(address.getHostAddress(), NO_PORT, localOrRemote(HostNames.isOnTheMachine(address)));
    }

    // The target for a file or folder being written, deleted, moved or made outside the project, by its absolute path
    public static Target ofFile(final String path) {
        return of(path, NO_PORT, Reach.REMOTE);
    }

    // The target for a native library being loaded: its name, as given to loadLibrary, or path, to load
    public static Target ofLibrary(final String library) {
        return of(library, NO_PORT, Reach.REMOTE);
    }

    public static Target ofDatabase(final String url) {
        return of(url, NO_PORT, Reach.REMOTE);
    }

    // The target for the JVM being ended by exit or halt, with a status: shown as exit(1)
    public static Target ofExit(final String method, final int status) {
        return of(method + "(" + status + ")", NO_PORT, Reach.REMOTE);
    }

    /** @return whether the target is inside this JVM, and so always allowed and reported only in log mode */
    public boolean isLocal() {
        return reach == Reach.LOCAL;
    }

    // Returns whether the target is another program on the machine, and so allowed but always reported.
    boolean isOnThisMachine() {
        return reach == Reach.MACHINE;
    }

    /** @return whether the address was never looked up, so an unplugged machine would fail to look it up */
    public boolean isUnresolved() {
        return reach == Reach.UNRESOLVED;
    }

    /** @return the target as the report shows it: {@code host:port}, a URL, or the name alone */
    public String text() {
        if (shownInReport != null) {
            return shownInReport;
        }
        return port == NO_PORT ? name : name + ":" + port;
    }
}
