package io.github.fiftieshousewife.airgap.localstart.databases;

import io.github.fiftieshousewife.airgap.localstart.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.LocalStartSettings;
import io.github.fiftieshousewife.airgap.localstart.SettingNames;
import java.io.Closeable;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The database servers the loop starts on this machine before the first start, and stops when it ends: a real
 * Postgres for each system whose stand-in approach is {@link #LOCAL_POSTGRES_SERVER}, from Zonky's embedded Postgres,
 * which the build fetches only then. Its database is the one the system's JDBC address names, else the first of its
 * databases, else its id; each of its databases is made too. The application reaches the server as another program on
 * the machine, which the agent allows and reports, as the user the server made for it, with its own password. A system
 * whose settings name a host setting must name a port setting too, and the other way round, so no setting moved to this
 * machine keeps production's port, which may be a tunnel's.
 */
public final class DatabaseServers implements Closeable {

    public static final String LOCAL_POSTGRES_SERVER = "local-postgres-server";
    private static final String POSTGRES_URL = "jdbc:postgresql://";

    private final Map<String, ServerAccess> addresses;
    private final List<PostgresProcess> processes;

    DatabaseServers(final Map<String, ServerAccess> addresses, final List<PostgresProcess> processes) {
        this.addresses = Collections.unmodifiableMap(addresses);
        this.processes = Collections.unmodifiableList(processes);
    }

    /** @return no servers, for a loop with no system that needs one */
    public static DatabaseServers none() {
        return new DatabaseServers(Collections.<String, ServerAccess>emptyMap(),
                Collections.<PostgresProcess>emptyList());
    }

    /**
     * @param settings the loop's settings, whose systems may need a server
     * @param launch how to start each server
     * @return the servers, started
     * @throws IOException if a system names a host setting without a port setting, or the other way round, or a
     *     server's libraries can't be fetched, or it doesn't start
     * @throws InterruptedException if the build is stopped while one starts
     */
    public static DatabaseServers start(final LocalStartSettings settings, final ServerLaunch launch)
            throws IOException, InterruptedException {
        checkPairs(settings.getSystems());
        final Map<String, ServerAccess> addresses = new LinkedHashMap<>();
        final List<PostgresProcess> processes = new ArrayList<>();
        try {
            for (final ExternalSystem system : settings.getSystems()) {
                if (LOCAL_POSTGRES_SERVER.equals(system.getApproach())) {
                    addresses.put(system.getId(), started(system, launch, processes));
                }
            }
        } catch (IOException | InterruptedException failed) {
            new DatabaseServers(addresses, processes).close();
            throw failed;
        }
        return new DatabaseServers(addresses, processes);
    }

    // Starts the system's server, adding it to those started, and returns how the application reaches it
    private static ServerAccess started(final ExternalSystem system, final ServerLaunch launch,
            final List<PostgresProcess> processes) throws IOException, InterruptedException {
        final String database = databaseOf(system);
        final PostgresProcess process = PostgresProcess.start(launch, system.getId(),
                toMake(database, system.getDatabases()));
        processes.add(process);
        return new ServerAccess(POSTGRES_URL + "localhost:" + process.getPort() + "/" + database, process.getUser(),
                process.getPassword());
    }

    // Before any server starts: each system's host and port settings come as a pair
    static void checkPairs(final List<ExternalSystem> systems) throws IOException {
        for (final ExternalSystem system : systems) {
            if (LOCAL_POSTGRES_SERVER.equals(system.getApproach())) {
                checkPair(system);
            }
        }
    }

    private static void checkPair(final ExternalSystem system) throws IOException {
        final boolean host = system.getSettings().stream().anyMatch(SettingNames::isHost);
        final boolean port = system.getSettings().stream().anyMatch(SettingNames::isPort);
        if (host != port) {
            final String missing = host ? "port" : "host";
            throw new IOException("system '" + system.getId() + "' lists a " + (host ? "host" : "port")
                    + " setting but no " + missing + " setting: list both, so the " + missing
                    + " can't stay production's");
        }
    }

    // The database the system's first Postgres JDBC address names, else its first database, else its id
    static String databaseOf(final ExternalSystem system) {
        for (final String address : system.getAddresses()) {
            if (address.startsWith(POSTGRES_URL) && address.indexOf('/', POSTGRES_URL.length()) > 0) {
                final String path = address.substring(address.indexOf('/', POSTGRES_URL.length()) + 1);
                return path.split("[?;]", 2)[0];
            }
        }
        return system.getDatabases().isEmpty() ? system.getId() : system.getDatabases().get(0);
    }

    // Each database to make, once, without postgres, which the server already has
    static List<String> toMake(final String database, final List<String> others) {
        final List<String> all = new ArrayList<>();
        all.add(database);
        all.addAll(others);
        final List<String> made = new ArrayList<>();
        all.stream().filter(name -> !"postgres".equals(name) && !made.contains(name)).forEach(made::add);
        return made;
    }

    /** @return the system's server, as a JDBC URL to its database, or null if it has none */
    public String address(final String system) {
        final ServerAccess access = addresses.get(system);
        return access == null ? null : access.getAddress();
    }

    /** @return the settings that give the system's user and password ({@link ServerAccess#loginSettings}), if any */
    public Map<String, String> loginSettings(final String system, final List<String> names) {
        final ServerAccess access = addresses.get(system);
        return access == null ? new LinkedHashMap<>() : access.loginSettings(names);
    }

    /** @return the port each server listens on */
    public Set<Integer> ports() {
        final Set<Integer> ports = new LinkedHashSet<>();
        processes.forEach(process -> ports.add(process.getPort()));
        return ports;
    }

    @Override
    public void close() throws IOException {
        for (final PostgresProcess process : processes) {
            process.close();
        }
    }
}
