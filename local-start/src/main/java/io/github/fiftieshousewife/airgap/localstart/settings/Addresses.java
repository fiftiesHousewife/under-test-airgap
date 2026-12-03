package io.github.fiftieshousewife.airgap.localstart.settings;

/**
 * Whether a call's target is one of a system's addresses: the same host, and the same port where both name one. A
 * target or an address may be {@code host}, {@code host:port}, a URL or a JDBC URL. Read by scanning, not by pattern,
 * so no address can make the reading slow.
 */
public final class Addresses {

    private Addresses() {
    }

    /**
     * @param target a call's target, as the report names it
     * @param address one of a system's addresses
     * @return whether they name the same host, and the same port where both name one
     */
    public static boolean match(final String target, final String address) {
        final String[] call = hostAndPort(target);
        final String[] system = hostAndPort(address);
        return !call[0].isEmpty() && call[0].equals(system[0]) && portsAgree(call[1], system[1]);
    }

    private static boolean portsAgree(final String one, final String other) {
        return one.isEmpty() || other.isEmpty() || one.equals(other);
    }

    // The host, in lower case, and the port, or empty: after any "//" and any user name, up to the path.
    static String[] hostAndPort(final String text) {
        final int scheme = text.indexOf("//");
        final String rest = scheme < 0 ? text.trim() : text.substring(scheme + 2);
        final String authority = rest.substring(0, endOf(rest, "/?;"));
        final String hostAndPort = authority.substring(authority.lastIndexOf('@') + 1);
        final int colon = hostAndPort.lastIndexOf(':');
        final boolean hasPort = colon > hostAndPort.lastIndexOf(']');
        final String host = hasPort ? hostAndPort.substring(0, colon) : hostAndPort;
        return new String[] {Kinds.lower(host.replace("[", "").replace("]", "")),
            hasPort ? hostAndPort.substring(colon + 1) : ""};
    }

    private static int endOf(final String text, final String stops) {
        for (int i = 0; i < text.length(); i++) {
            if (stops.indexOf(text.charAt(i)) >= 0) {
                return i;
            }
        }
        return text.length();
    }
}
