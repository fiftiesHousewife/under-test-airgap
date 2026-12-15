package io.github.fiftieshousewife.airgap.agent;

import java.net.InetSocketAddress;
import java.net.SocketAddress;

/**
 * The kinds of risky call the agent catches, named as the report names them: looking up a host name; a TCP connection,
 * through a socket or a channel; a UDP connection or packet; starting another program; a JNDI lookup of a directory or
 * registry on another machine (LDAP, RMI, DNS or CORBA); loading a native library, whose code the agent can't see
 * into; reading a file a fresh checkout wouldn't have, such as one git doesn't track; writing, creating, deleting,
 * renaming or moving a file, or making a folder, outside the project; and ending the
 * JVM with {@code System.exit} or {@code Runtime.halt} while a test is running; and TIBCO Rendezvous transports, sends
 * and listeners, whose traffic goes through a daemon on the machine itself, so the network hooks see only loopback; and
 * connections to Unix domain sockets, such as a container engine's. A database is the kind of a JDBC connection that
 * the test bench sent to a stand-in: it is recorded, never decided.
 */
public enum Kind {

    HOST_LOOKUP("host-lookup"),
    TCP("tcp"),
    UDP("udp"),
    PROCESS("process"),
    JNDI("jndi"),
    NATIVE_LIBRARY("native-library"),
    FILE_WRITE("file-write"),
    FILE_READ("file-read"),
    EXIT("exit"),
    TIBCO_RV("tibco-rv"),
    UNIX_SOCKET("unix-socket"),
    DATABASE("database");

    private final String reportName;

    Kind(final String reportName) {
        this.reportName = reportName;
    }

    // Returns true for a host lookup, a TCP or UDP call, or a connection to a Unix socket
    boolean isNetwork() {
        return this == HOST_LOOKUP || this == TCP || this == UDP || this == UNIX_SOCKET;
    }

    // Returns the kind of a connection to an address: a Unix socket for anything but an internet address
    public static Kind ofConnection(final SocketAddress address) {
        return address == null || address instanceof InetSocketAddress ? TCP : UNIX_SOCKET;
    }

    // Returns true for the kinds the JDK makes for itself while it does another kind, so a probe lets them be
    boolean isTheJdksOwnWork() {
        return this == NATIVE_LIBRARY || this == EXIT || this == FILE_WRITE || this == FILE_READ;
    }

    /**
     * The kind's name in the report.
     *
     * @return the name, for example {@code host-lookup}
     */
    public String getReportName() {
        return reportName;
    }
}
