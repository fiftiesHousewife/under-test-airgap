package io.github.fiftieshousewife.airgap.localstart.servers.mail;

import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import io.github.fiftieshousewife.airgap.standins.mail.MailServer;
import io.github.fiftieshousewife.airgap.standins.mail.MailTls;
import java.io.Closeable;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.net.ssl.SSLContext;

/**
 * The mail stand-ins the loop runs on this machine for its length: an SMTP server for each system whose approach is
 * {@link #APPROACH}, taking every message the application sends and noting each in {@link #LOG} in the loop's folder.
 * A setting that holds only the mail server's host or port gets that part of its address. A system no setting points
 * at, whose address is on this machine, as one an application reads from its database, is listened for there.
 */
public final class MailServers implements Closeable {

    public static final String APPROACH = "mail-server";
    public static final String LOG = "stand-in-mail.jsonl";

    private final Map<String, MailServer> servers;

    private MailServers(final Map<String, MailServer> servers) {
        this.servers = Collections.unmodifiableMap(servers);
    }

    /** @return no mail stand-ins, for a loop that stands in for no systems */
    public static MailServers none() {
        return new MailServers(Collections.<String, MailServer>emptyMap());
    }

    /**
     * Starts a server for each system whose approach is {@link #APPROACH}, each taking TLS with one certificate made
     * for the run (see MailTls).
     *
     * @param settings the loop's settings
     * @param log where each server notes what it takes
     * @return the servers started
     * @throws IOException if a server couldn't listen, or the certificate couldn't be made
     */
    public static MailServers start(final LocalStartSettings settings, final MailLog log) throws IOException {
        final Map<String, MailServer> started = new LinkedHashMap<>();
        boolean listening = false;
        try {
            startEach(settings, log, started);
            listening = true;
        } finally {
            if (!listening) {
                started.values().forEach(MailServer::close);
            }
        }
        return new MailServers(started);
    }

    private static void startEach(final LocalStartSettings settings, final MailLog log,
            final Map<String, MailServer> started) throws IOException {
        SSLContext tls = null;
        for (final ExternalSystem system : settings.getSystems()) {
            if (APPROACH.equals(system.getApproach())) {
                tls = tls == null ? MailTls.certified(log.timeSource()) : tls;
                started.put(system.getId(), MailServer.start(log.named(system.getId()),
                        new MailTls(tls, MailAddresses.trusted(system)), MailAddresses.ownPort(system)));
            }
        }
    }

    /**
     * @param system a mail system
     * @return where its stand-in listens, as smtp://localhost:port, when the application dials the system's own
     *     address on this machine, as one that reads its mail server from its database does; else null, as a setting
     *     points the application at a port chosen for the run
     */
    public static String ownAddress(final ExternalSystem system) {
        final int port = MailAddresses.ownPort(system);
        return port > 0 ? "smtp://localhost:" + port : null;
    }

    /**
     * @param system the system's id
     * @return where the system's server listens, as smtp://host:port, or null if it has none
     */
    public String address(final String system) {
        final MailServer server = servers.get(system);
        return server == null ? null : server.address();
    }

    /** @return the ports the servers listen on */
    public Set<Integer> ports() {
        return servers.values().stream().map(MailServer::port).collect(Collectors.toSet());
    }

    @Override
    public void close() {
        servers.values().forEach(MailServer::close);
    }
}
