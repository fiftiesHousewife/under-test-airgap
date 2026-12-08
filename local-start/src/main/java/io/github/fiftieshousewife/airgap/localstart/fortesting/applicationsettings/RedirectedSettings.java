package io.github.fiftieshousewife.airgap.localstart.fortesting.applicationsettings;

import io.github.fiftieshousewife.airgap.localstart.databases.DialectStandIns;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

// The settings of a database whose address the application builds in code, from a host setting: each keeps its form,
// its host the stand-in's own name, <system>.airgap.invalid, which never resolves; and the agent's redirect line for
// each port, keyed by that name, so the agent sends each connection to H2 in the database's dialect.
public final class RedirectedSettings {

    public static final String FILE = "airgap-jdbc-redirects.txt";
    private static final String NAME = ".airgap.invalid";

    private RedirectedSettings() {
    }

    // Whether a setting holds only a host of the system, so the application builds the address in code
    public static boolean isNeeded(final ExternalSystem system, final Map<String, String> held) {
        return held.values().stream().anyMatch(value -> isHostOf(system, value));
    }

    // Whether the value is the host one of the system's addresses names
    static boolean isHostOf(final ExternalSystem system, final String value) {
        return DialectStandIns.hostsAndPorts(system).stream().map(RedirectedSettings::hostIn)
                .anyMatch(value::equalsIgnoreCase);
    }

    public static Map<String, String> settings(final ExternalSystem system, final Map<String, String> held) {
        final Map<String, String> each = new TreeMap<>();
        held.forEach((name, value) -> each.put(name, withStandInHost(system, value)));
        each.putAll(system.getAlso());
        return each;
    }

    // The loop's redirect lines, each with the stand-in's own host in place of the system's; then, with a changelog
    // fixture, the database Liquibase made from it, and the stubs of the system's procedures, if it has them
    public static List<String> lines(final ExternalSystem system, final boolean changelog, final String stubs)
            throws IOException {
        final StringBuilder options = new StringBuilder();
        if (changelog) {
            options.append(" database=").append(system.getId());
        }
        if (stubs != null) {
            options.append(" stubs=classpath:").append(stubs);
        }
        return DialectStandIns.redirects(system, null).stream()
                .map(line -> hostOf(system) + line.substring(line.indexOf(' ')) + options)
                .distinct().collect(Collectors.toList());
    }

    public static String hostOf(final ExternalSystem system) {
        return system.getId() + NAME;
    }

    // The value with each host of the system, in any case, made the stand-in's own
    private static String withStandInHost(final ExternalSystem system, final String value) {
        String standing = value;
        for (final String hostAndPort : DialectStandIns.hostsAndPorts(system)) {
            final String host = hostIn(hostAndPort);
            int at = indexOf(standing, host, 0);
            while (at >= 0) {
                standing = standing.substring(0, at) + hostOf(system) + standing.substring(at + host.length());
                at = indexOf(standing, host, at + hostOf(system).length());
            }
        }
        return standing;
    }

    // Where the host name is in the text from a point, in any case, or -1
    private static int indexOf(final String text, final String host, final int from) {
        for (int at = from; at + host.length() <= text.length(); at++) {
            if (text.regionMatches(true, at, host, 0, host.length())) {
                return at;
            }
        }
        return -1;
    }

    private static String hostIn(final String hostAndPort) {
        return hostAndPort.split(" ")[0];
    }
}
