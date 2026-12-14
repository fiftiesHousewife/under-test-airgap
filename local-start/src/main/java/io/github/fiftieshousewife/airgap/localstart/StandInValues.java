package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.databases.DatabaseServers;
import io.github.fiftieshousewife.airgap.localstart.servers.MailServers;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.SettingNames;
import java.net.URI;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;

// The value that stands in for a system, and the other settings it needs. In order: the value the system names; the
// address of its stand-in server, with the path of its own HTTP address, or of its database server, which a setting
// holding only a host or a port gets that part of, as a mail server's does; the value its approach gives its kind; or,
// for a database whose approach is {@link #IN_PROCESS_SERVER}, an in-memory H2 database, in the mode of the one it
// stands in for, with H2's driver and, for Spring's data source, a schema Hibernate makes from the entities.
final class StandInValues {

    static final String IN_PROCESS_SERVER = "in-process-server";

    private static final String H2 = "jdbc:h2:";
    private static final String[][] H2_MODES = {{"jdbc:postgresql:", "PostgreSQL"}, {"jdbc:mysql:", "MySQL"},
        {"jdbc:mariadb:", "MariaDB"}, {"jdbc:oracle:", "Oracle"}, {"jdbc:sqlserver:", "MSSQLServer"},
        {"jdbc:db2:", "DB2"}};

    private final Map<String, Map<String, String>> approachValues;
    private final UnaryOperator<String> servers;

    // servers: the address of each system's stand-in server or database server, by its id, or null for none
    StandInValues(final Map<String, Map<String, String>> approachValues, final UnaryOperator<String> servers) {
        this.approachValues = approachValues;
        this.servers = servers;
    }

    // The value the system's settings get before any start, or null if it has no approach chosen or no settings
    String firstPassValue(final ExternalSystem system) {
        return system.isChosen() && !system.getSettings().isEmpty() ? valueFor(system, "") : null;
    }

    // Returns the system's stand-in value, or null if nothing gives one
    String valueFor(final ExternalSystem system, final String callKind) {
        if (system.getValue() != null) {
            return system.getValue();
        }
        final String served = servers.apply(system.getId());
        return served != null ? served + pathOf(system)
                : fromApproach(system, system.kindOrFromAddress() == null ? callKind : system.kindOrFromAddress());
    }

    // The value the system's approach gives its kind, or else, for an in-process database, H2
    private String fromApproach(final ExternalSystem system, final String kind) {
        final String template = approachValues.getOrDefault(system.getApproach(),
                Collections.<String, String>emptyMap()).get(kind);
        if (template != null) {
            return template.replace("{id}", system.getId());
        }
        return IN_PROCESS_SERVER.equals(system.getApproach()) && "database".equals(kind) ? h2For(system) : null;
    }

    // Returns the settings an H2 value needs besides the address: its driver, and the schema made for Spring's
    private static Map<String, String> alsoFor(final Iterable<String> names, final String value) {
        final Map<String, String> also = new LinkedHashMap<>();
        if (!value.startsWith(H2)) {
            return also;
        }
        for (final String name : names) {
            if (name.endsWith(".url")) {
                also.put(name.substring(0, name.length() - "url".length()) + "driver-class-name", "org.h2.Driver");
            }
            if (name.startsWith("spring.datasource.")) {
                also.put("spring.jpa.hibernate.ddl-auto", "update");
            }
        }
        return also;
    }

    // Returns the settings for a system: its own setting names given the value, the H2 extras, then its own extras
    static Map<String, String> settingsFor(final ExternalSystem system, final Iterable<String> names,
            final String value) {
        final Map<String, String> settings = new LinkedHashMap<>();
        names.forEach(name -> settings.put(name, forSetting(system, name, value)));
        settings.putAll(alsoFor(names, value));
        portsBeside(system, names, value).forEach(settings::putIfAbsent);
        settings.putAll(system.getAlso());
        return settings;
    }

    // A mail server's host setting, named alone, moves its port setting with it, so the port stays the stand-in's
    private static Map<String, String> portsBeside(final ExternalSystem system, final Iterable<String> names,
            final String value) {
        final Map<String, String> ports = new LinkedHashMap<>();
        if (MailServers.APPROACH.equals(system.getApproach())) {
            names.forEach(name -> Optional.of(name).filter(SettingNames::isHost).map(SettingNames::portBeside)
                    .ifPresent(port -> ports.put(port, forSetting(system, port, value))));
        }
        return ports;
    }

    // A setting that holds only a host or a port gets that part of its local database or mail server's address
    private static String forSetting(final ExternalSystem system, final String name, final String value) {
        final URI server = serverOf(system.getApproach(), value);
        if (server == null) {
            return value;
        }
        if (SettingNames.isHost(name)) {
            return server.getHost();
        }
        return SettingNames.isPort(name) ? String.valueOf(server.getPort()) : value;
    }

    private static URI serverOf(final String approach, final String value) {
        if (DatabaseServers.LOCAL_POSTGRES_SERVER.equals(approach) && value.startsWith("jdbc:")) {
            return URI.create(value.substring("jdbc:".length()));
        }
        return MailServers.APPROACH.equals(approach) && value.startsWith("smtp://") ? URI.create(value) : null;
    }

    private static String h2For(final ExternalSystem system) {
        final String mode = modeOf(system);
        return H2 + "mem:" + system.getId() + ";DB_CLOSE_DELAY=-1" + (mode == null ? "" : ";MODE=" + mode);
    }

    // The H2 mode of the database the system's first JDBC address names, or null
    private static String modeOf(final ExternalSystem system) {
        for (final String address : system.getAddresses()) {
            for (final String[] mode : H2_MODES) {
                if (address.startsWith(mode[0])) {
                    return mode[1];
                }
            }
        }
        return null;
    }

    // The path of the system's first HTTP address, so a server stands in for a base URL with a path in it
    private static String pathOf(final ExternalSystem system) {
        for (final String address : system.getAddresses()) {
            if (address.startsWith("http://") || address.startsWith("https://")) {
                return withoutRoot(URI.create(address).getRawPath());
            }
        }
        return "";
    }

    private static String withoutRoot(final String path) {
        return path == null || "/".equals(path) ? "" : path;
    }
}
