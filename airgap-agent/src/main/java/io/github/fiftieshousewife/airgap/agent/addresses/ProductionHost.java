package io.github.fiftieshousewife.airgap.agent.addresses;

import java.io.IOException;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Stops the agent starting on a production machine: one whose short host name, the part before the first dot, matches
 * the settings file's {@code production_hosts} in full, ignoring case; by default {@code .*p}, a name ending in p, as
 * many companies name their production hosts. The JVM stops with why, so nothing runs there under the agent: not a
 * test, the local-start loop, or an application started with it by mistake.
 */
public final class ProductionHost {

    private static final Path LINUX_HOST_NAME = Paths.get("/proc/sys/kernel/hostname");

    private ProductionHost() {
    }

    /**
     * @param pattern the production hosts' pattern, from the settings file
     * @throws IllegalStateException if this machine's host name matches it
     */
    public static void refuseToStartOnOne(final String pattern) {
        final String host = name();
        if (isOne(host, pattern)) {
            throw new IllegalStateException("airgap agent: not started, and the JVM stopped: this machine's host name, "
                    + host + ", matches production_hosts, " + pattern + ", so it may be a production server. If it"
                    + " isn't, set production_hosts in testing/airgap.yaml to a pattern that leaves it out.");
        }
    }

    // Whether a host's short name matches the pattern in full, ignoring case; an unknown host never does
    static boolean isOne(final String host, final String pattern) {
        if (host == null || host.isEmpty()) {
            return false;
        }
        final int dot = host.indexOf('.');
        final String shortName = dot < 0 ? host : host.substring(0, dot);
        return Pattern.compile(pattern, Pattern.CASE_INSENSITIVE).matcher(shortName).matches();
    }

    // The host name from the environment, then from Linux's own file, and only then by asking the JDK
    static String name() {
        final String named = firstOf(System.getenv("HOSTNAME"), System.getenv("COMPUTERNAME"));
        return named != null ? named : fromTheSystem();
    }

    // The first of the two that holds a name, or null if neither does, an empty one included
    static String firstOf(final String first, final String second) {
        if (isNamed(first)) {
            return first;
        }
        return isNamed(second) ? second : null;
    }

    private static boolean isNamed(final String name) {
        return name != null && !name.isEmpty();
    }

    private static String fromTheSystem() {
        try {
            if (Files.isReadable(LINUX_HOST_NAME)) {
                return new String(Files.readAllBytes(LINUX_HOST_NAME), StandardCharsets.US_ASCII).trim();
            }
            return InetAddress.getLocalHost().getHostName().toLowerCase(Locale.ROOT);
        } catch (IOException unknown) {
            return null;
        }
    }
}
