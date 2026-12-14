package io.github.fiftieshousewife.airgap.localstart.servers;

import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.Closeable;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The mail stand-ins the loop runs on this machine for its length: an SMTP server for each system whose approach is
 * {@link #APPROACH}, taking every message the application sends and noting each in {@link #LOG} in the loop's folder.
 * A setting that holds only the mail server's host or port gets that part of its address.
 */
public final class MailServers implements Closeable {

    public static final String APPROACH = "mail-server";
    public static final String LOG = "stand-in-mail.jsonl";

    private final Map<String, MailServer> servers;

    private MailServers(final Map<String, MailServer> servers) {
        this.servers = Collections.unmodifiableMap(servers);
    }

    static MailServers none() {
        return new MailServers(Collections.<String, MailServer>emptyMap());
    }

    // Starts a server for each system whose approach is APPROACH, each noting what it takes in the log
    static MailServers start(final LocalStartSettings settings, final MailLog log) throws IOException {
        final Map<String, MailServer> started = new LinkedHashMap<>();
        for (final ExternalSystem system : settings.getSystems()) {
            if (APPROACH.equals(system.getApproach())) {
                started.put(system.getId(), MailServer.start(log.named(system.getId())));
            }
        }
        return new MailServers(started);
    }

    // Where the system's server listens, as smtp://host:port, or null if it has none
    String address(final String system) {
        final MailServer server = servers.get(system);
        return server == null ? null : server.address();
    }

    Set<Integer> ports() {
        return servers.values().stream().map(MailServer::port).collect(Collectors.toSet());
    }

    @Override
    public void close() {
        servers.values().forEach(MailServer::close);
    }
}
