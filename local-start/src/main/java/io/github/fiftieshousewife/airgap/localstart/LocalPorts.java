package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.databases.DatabaseServers;
import io.github.fiftieshousewife.airgap.localstart.servers.StandInServers;
import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * The ports on this machine a start may connect to: those the loop opened, for its stand-in servers and database
 * servers, and those the settings' {@code local_ports} list. Any other port here may be another program, or a tunnel
 * or port-forward that leads anywhere, production included, so a start that connected to one, which the agent allowed
 * as this machine's, stops the loop.
 */
public final class LocalPorts {

    private final Set<Integer> allowed = new HashSet<>();

    /**
     * @param servers the stand-in servers local start opened
     * @param databases the database servers it opened
     * @param listed the ports the settings list
     * @return the ports a launch may connect to on this machine
     */
    static LocalPorts of(final StandInServers servers, final DatabaseServers databases,
            final Collection<Integer> listed) {
        final Set<Integer> opened = new HashSet<>(servers.ports());
        opened.addAll(databases.ports());
        return new LocalPorts(opened, listed);
    }

    /**
     * @param opened the ports the loop's own servers listen on
     * @param listed the ports the settings' {@code local_ports} list
     */
    public LocalPorts(final Collection<Integer> opened, final Collection<Integer> listed) {
        allowed.addAll(opened);
        allowed.addAll(listed);
    }

    /** @return no port allowed: any connection to a port on this machine stops the loop */
    public static LocalPorts none() {
        return new LocalPorts(Collections.<Integer>emptySet(), Collections.<Integer>emptySet());
    }

    /**
     * @param report the agent's report of a start
     * @return why the loop stops, for the first connection to a port on this machine not allowed, or null for none
     * @throws IOException if the report can't be read
     */
    public String stopFor(final File report) throws IOException {
        for (final Map<?, ?> line : RefusedCall.lines(report)) {
            if (isToThisMachine(line) && !allowed.contains(portOf(String.valueOf(line.get("target"))))) {
                return "stopped: the start connected to " + line.get("target") + " on this machine, a port the loop"
                        + " didn't open: another program, or a tunnel that may lead anywhere, production included."
                        + " Close it, or list the port in local_ports if it's a local service the application needs.";
            }
        }
        return null;
    }

    private static boolean isToThisMachine(final Map<?, ?> line) {
        return "tcp".equals(line.get("kind")) && "allowed".equals(line.get("outcome"))
                && "this-machine".equals(line.get("allowed_by"));
    }

    // The port after the target's last colon, or -1 if it names none
    static int portOf(final String target) {
        final String port = target.substring(target.lastIndexOf(':') + 1);
        return !port.isEmpty() && port.chars().allMatch(Character::isDigit) && port.length() <= 5
                ? Integer.parseInt(port) : -1;
    }
}
