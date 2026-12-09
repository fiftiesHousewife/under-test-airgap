package io.github.fiftieshousewife.airgap.localstart.servers;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.settings.ExternalSystem;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The stand-in servers the loop runs on this machine for its length: one for each system whose approach is {@link
 * #RECORDED_RESPONSES}, answering from its {@link RecordedResponses}, or {@link SigningKeys#APPROACH}, serving the
 * loop's {@link SigningKeys} as a key set. The application reaches them as another program, which the agent allows.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The build's own files")
public final class StandInServers implements Closeable {

    public static final String RECORDED_RESPONSES = "recorded-responses";

    private final Map<String, ResponseServer> servers;

    private StandInServers(final Map<String, ResponseServer> servers) {
        this.servers = Collections.unmodifiableMap(servers);
    }

    /** @return no servers, for a loop with no system that needs one */
    public static StandInServers none() {
        return new StandInServers(Collections.<String, ResponseServer>emptyMap());
    }

    /**
     * @param settings the loop's settings, whose systems may need servers
     * @param fixtures where each system's recorded answers are kept
     * @return the servers, started, logging nothing
     * @throws IOException if a system's answers can't be read, or a server can't start
     */
    public static StandInServers start(final LocalStartSettings settings, final Fixtures fixtures) throws IOException {
        return start(settings, fixtures, Exchanges.none());
    }

    /**
     * @param settings the loop's settings, whose systems may need servers
     * @param fixtures where each system's recorded answers are kept
     * @param log where every request the servers are sent, and its answer, is written
     * @return the servers, started
     * @throws IOException if a system's answers can't be read, or a server can't start
     */
    public static StandInServers start(final LocalStartSettings settings, final Fixtures fixtures, final Exchanges log)
            throws IOException {
        final Map<String, ResponseServer> started = new LinkedHashMap<>();
        try {
            for (final ExternalSystem system : settings.getSystems()) {
                final RecordedResponses served = served(system, fixtures, log.folder());
                if (served != null) {
                    started.put(system.getId(), ResponseServer.start(served, log.named(system.getId())));
                }
            }
        } catch (IOException failed) {
            started.values().forEach(ResponseServer::close);
            throw failed;
        }
        return new StandInServers(started);
    }

    // Its recorded answers, or its key set, or null for a system with no server
    private static RecordedResponses served(final ExternalSystem system, final Fixtures fixtures, final File folder)
            throws IOException {
        return RECORDED_RESPONSES.equals(system.getApproach()) ? RecordedResponses.read(fixtures, system.getId())
                : SigningKeys.servedFor(system, folder);
    }

    // Returns where the system's server listens, as http://host:port, or null if it has none
    public String address(final String system) {
        final ResponseServer server = servers.get(system);
        return server == null ? null : server.address();
    }

    /** @return the port each server listens on */
    public Set<Integer> ports() {
        final Set<Integer> ports = new LinkedHashSet<>();
        servers.values().forEach(server -> ports.add(server.port()));
        return ports;
    }

    /**
     * @param parsed requests the application sent, with the types it reads their answers into
     * @return for each type, after its parser and a tab if the agent named one, the requests to these servers with no
     *     answer yet, as {system, METHOD, path}
     */
    public Map<String, List<String[]>> wanted(final List<ParsedRequest> parsed) {
        final Map<String, List<String[]>> wanted = new LinkedHashMap<>();
        for (final ParsedRequest request : parsed) {
            servers.forEach((system, server) -> {
                final String path = pathUnder(server.address(), request.getUrl());
                if (path != null && !request.getType().isEmpty()
                        && server.answerTo(request.getMethod(), path) == null) {
                    wanted.computeIfAbsent(request.getWanted(), type -> new ArrayList<>())
                            .add(new String[] {system, request.getMethod(), path});
                }
            });
        }
        return wanted;
    }

    // The URL's path, without its query, if the URL is the server's; else null
    private static String pathUnder(final String address, final String url) {
        if (!url.startsWith(address + "/")) {
            return null;
        }
        final String rest = url.substring(address.length());
        final int query = rest.indexOf('?');
        return query < 0 ? rest : rest.substring(0, query);
    }

    // From now on, the system's server answers the request, "METHOD path", with the answer
    void serve(final String system, final String request, final RecordedResponses.Answer answer) {
        servers.get(system).serve(request, answer);
    }

    // Writes each system's built answers, in the recorded answers' format, to <folder>/<system>.json
    void writeBuilt(final File folder) throws IOException {
        for (final Map.Entry<String, ResponseServer> server : servers.entrySet()) {
            final Map<String, RecordedResponses.Answer> built = server.getValue().built();
            if (!built.isEmpty()) {
                TextFiles.write(new File(folder, server.getKey() + ".json"), RecordedResponses.written(built));
            }
        }
    }

    /** @return each request a server had no recorded answer for, as "system: METHOD path" */
    public List<String> unanswered() {
        final List<String> all = new ArrayList<>();
        servers.forEach((system, server) -> server.unanswered().forEach(request -> all.add(system + ": " + request)));
        return all;
    }

    @Override
    public void close() {
        servers.values().forEach(ResponseServer::close);
    }
}
