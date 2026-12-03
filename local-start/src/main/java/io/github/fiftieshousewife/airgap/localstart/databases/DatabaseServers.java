package io.github.fiftieshousewife.airgap.localstart.databases;

import io.github.fiftieshousewife.airgap.localstart.schemas.SchemaFiles;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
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
 * databases, else its id; each of its databases is made too, and before each start made fresh, with the system's
 * schema. The application reaches the server as another program on
 * the machine, which the agent allows and reports, as the user the server made for it, with its own password. A system
 * whose settings name a host setting must name a port setting too, and the other way round, so no setting moved to this
 * machine keeps production's port, which may be a tunnel's.
 */
public final class DatabaseServers implements Closeable {

    public static final String LOCAL_POSTGRES_SERVER = "local-postgres-server";

    private final Map<String, ServerAccess> addresses;
    private final Map<ExternalSystem, PostgresProcess> processes;
    private final SchemaFiles schemas;

    DatabaseServers(final Map<String, ServerAccess> addresses, final Map<ExternalSystem, PostgresProcess> processes,
            final SchemaFiles schemas) {
        this.addresses = Collections.unmodifiableMap(addresses);
        this.processes = Collections.unmodifiableMap(processes);
        this.schemas = schemas;
    }

    /** @return no servers, for a loop with no system that needs one */
    public static DatabaseServers none() {
        return new DatabaseServers(Collections.<String, ServerAccess>emptyMap(),
                Collections.<ExternalSystem, PostgresProcess>emptyMap(), null);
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
        PostgresSystems.checkPairs(settings.getSystems());
        final Map<String, ServerAccess> addresses = new LinkedHashMap<>();
        final Map<ExternalSystem, PostgresProcess> processes = new LinkedHashMap<>();
        try {
            for (final ExternalSystem system : settings.getSystems()) {
                if (LOCAL_POSTGRES_SERVER.equals(system.getApproach())) {
                    addresses.put(system.getId(), started(system, launch, processes));
                }
            }
        } catch (IOException | InterruptedException failed) {
            new DatabaseServers(addresses, processes, null).close();
            throw failed;
        }
        return new DatabaseServers(addresses, processes, launch.getSchemas());
    }

    // Starts the system's server, adding it to those started, and returns how the application reaches it
    private static ServerAccess started(final ExternalSystem system, final ServerLaunch launch,
            final Map<ExternalSystem, PostgresProcess> processes) throws IOException, InterruptedException {
        final String database = PostgresSystems.databaseOf(system);
        final PostgresProcess process = PostgresProcess.start(launch, system.getId(),
                PostgresSystems.toMake(database, system.getDatabases()));
        processes.put(system, process);
        return new ServerAccess(PostgresSystems.POSTGRES_URL + "localhost:" + process.getPort() + "/" + database,
                process.getUser(), process.getPassword());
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
        processes.values().forEach(process -> ports.add(process.getPort()));
        return ports;
    }

    /**
     * Makes each server's database fresh before a start: the application user's tables dropped, and the system's
     * schema, kept or inferred, made, so every start begins on the same data, as H2 in memory does.
     *
     * @throws IOException if a server can't, such as for a schema statement Postgres refuses
     * @throws InterruptedException if the build is stopped meanwhile
     */
    public void fresh() throws IOException, InterruptedException {
        for (final Map.Entry<ExternalSystem, PostgresProcess> each : processes.entrySet()) {
            final File schema = schemas == null ? null : schemas.of(each.getKey());
            each.getValue().fresh(PostgresSystems.databaseOf(each.getKey()),
                    schema != null && schema.isFile() ? schema : null);
        }
    }

    @Override
    public void close() throws IOException {
        for (final PostgresProcess process : processes.values()) {
            process.close();
        }
    }
}
