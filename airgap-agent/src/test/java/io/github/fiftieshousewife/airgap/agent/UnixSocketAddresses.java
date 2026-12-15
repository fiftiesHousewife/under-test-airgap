package io.github.fiftieshousewife.airgap.agent;

import java.net.SocketAddress;

// Unix domain socket addresses, as the JDK's from Java 16 print themselves: their path. The agent is compiled for
// Java 8, so it knows them only as addresses that aren't internet addresses.
final class UnixSocketAddresses {

    private UnixSocketAddresses() {
    }

    static SocketAddress of(final String path) {
        return new SocketAddress() {
            private static final long serialVersionUID = 1L;

            @Override
            public String toString() {
                return path;
            }
        };
    }
}
