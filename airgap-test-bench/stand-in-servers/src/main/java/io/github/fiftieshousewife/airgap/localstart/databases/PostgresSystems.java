package io.github.fiftieshousewife.airgap.localstart.databases;

import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.SettingNames;
import java.io.IOException;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// What a system whose stand-in is a local Postgres asks of it: its database, the others to make, and host and port
// settings that come as a pair. POSTGRES_URL is how a Postgres JDBC address starts.
final class PostgresSystems {

    static final String POSTGRES_URL = "jdbc:postgresql://";

    private static final Pattern SETTINGS = Pattern.compile("[?;]");

    private PostgresSystems() {
    }

    // Before any server starts: each system's host and port settings come as a pair
    static void checkPairs(final List<ExternalSystem> systems) throws IOException {
        for (final ExternalSystem system : systems) {
            if (DatabaseServers.LOCAL_POSTGRES_SERVER.equals(system.getApproach())) {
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
            final int slash = address.indexOf('/', POSTGRES_URL.length());
            if (address.startsWith(POSTGRES_URL) && slash > 0) {
                return SETTINGS.split(address.substring(slash + 1), 2)[0];
            }
        }
        return system.getDatabases().isEmpty() ? system.getId() : system.getDatabases().get(0);
    }

    // Each database to make, once, without postgres, which the server already has
    static List<String> toMake(final String database, final List<String> others) {
        return Stream.concat(Stream.of(database), others.stream()).filter(name -> !"postgres".equals(name))
                .distinct().collect(Collectors.toList());
    }
}
