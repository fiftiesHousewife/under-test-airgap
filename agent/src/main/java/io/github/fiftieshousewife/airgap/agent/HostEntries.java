package io.github.fiftieshousewife.airgap.agent;

import java.util.regex.Pattern;

/**
 * Entries that name a host: {@code host}, any port, or {@code host:port}; with no colon, or several (an IPv6 address),
 * only a host. A host is named exactly, or, begun {@code *.}, as every name below the domain after it:
 * {@code *.prod.example.com} matches {@code db.prod.example.com} and {@code a.b.prod.example.com}, but not
 * {@code prod.example.com}. A {@code *} anywhere else, or before fewer than two names, would match nearly anything, so
 * such an entry is refused.
 */
public final class HostEntries {

    private static final Pattern WILDCARD = Pattern.compile("^\\*\\.[^*.:]+\\.[^*:]+(?::\\d+)?$");

    private HostEntries() {
    }

    /**
     * @param entry an entry naming a host, in lower case
     * @throws IllegalArgumentException if a {@code *} in it would match nearly anything
     */
    public static void check(final String entry) {
        if (entry.indexOf('*') >= 0 && !WILDCARD.matcher(entry).matches()) {
            throw new IllegalArgumentException("'" + entry + "' would match nearly any host: a * may only begin a"
                    + " host, before at least two names, as in *.prod.example.com");
        }
    }

    /**
     * @param entry an entry naming a host, in lower case
     * @param host the host called, in lower case
     * @param port the port called, or -1 for a call with none, such as a lookup
     * @return whether the entry names it
     */
    public static boolean matches(final String entry, final String host, final int port) {
        final int colon = entry.lastIndexOf(':');
        if (colon < 0 || entry.indexOf(':') != colon) {
            return names(entry, host);
        }
        return names(entry.substring(0, colon), host) && portMatches(entry.substring(colon + 1), port);
    }

    private static boolean names(final String allowed, final String host) {
        return allowed.startsWith("*.") ? host.endsWith(allowed.substring(1)) : allowed.equals(host);
    }

    // A call with no port, such as a lookup, matches any port.
    private static boolean portMatches(final String allowed, final int port) {
        return port < 0 || allowed.equals(String.valueOf(port));
    }
}
