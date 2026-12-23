package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.StandInDatabases;
import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.JvmSettingsRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.InAppSolver;
import io.github.fiftieshousewife.airgap.testbench.explore.record.BesideRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.testbench.openapi.Sent;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import lombok.Builder;

/**
 * Runs creates through their handlers' graphs on the application the test bench keeps running (see GraphCreates), each
 * create's rows made first through the API: the application's classes indexed once, its JVM's settings and the
 * stand-in database read, each request sent over the wire given, and each logged, then each create's chain, to
 * {@value #FILE} beside the SQL record.
 */
@Builder
public final class GraphRun {

    public static final String FILE = "graph-creates.jsonl";
    private final KeptApplication app;
    private final ExploreSettings settings;
    private final ServerFaults faults;
    private final Wire wire;
    @Builder.Default private final Map<String, Map<String, Object>> given = Collections.emptyMap();

    /** Sends a create's request and reads its response. */
    public interface Wire {
        /**
         * @param create the create's route, as the document's operation names it: {@code POST /clients}
         * @param body the request's body, as JSON values
         * @param request the request, its body and the id the agent keeps its records by in it
         * @return its status and its response's text
         * @throws IOException if it couldn't be sent
         */
        ReplaySending.Response send(String create, Map<String, Object> body, Sent request) throws IOException;
    }

    /**
     * @param asked the creates to run, by their routes, each with the rows it needs made first
     * @return how each ended, by its route; the creates run first for its rows are in its chain, logged
     * @throws IOException if the application's classes, its document or its records can't be read
     */
    public Map<String, Next> run(final List<String> asked) throws IOException {
        try (GraphSession session = open()) {
            return session.run(asked);
        }
    }

    /**
     * @return a session that runs creates as often as asked, the classes indexed and the database opened once, each
     *     create's rows made first kept for the next
     * @throws IOException if the application's classes, its document or its stand-in database can't be read
     */
    public GraphSession open() throws IOException {
        final List<AutoCloseable> held = new ArrayList<>();
        GraphSession opened = null;
        try {
            opened = opening(held);
            return opened;
        } finally {
            if (opened == null) {
                GraphSession.failures(held);
            }
        }
    }

    // The session, each thing it opens put first in the list as it opens, so a failure closes the last opened first
    private GraphSession opening(final List<AutoCloseable> held) throws IOException {
        try {
            final URLClassLoader loader = app.loader();
            held.add(0, loader);
            final Connection database = StandInDatabases.largest(BesideRecord.standIns(app.record()));
            held.add(0, database);
            final InAppSolver classes = InAppSolver.loaded(app.folders(), loader);
            held.add(0, classes);
            final String document = new String(Files.readAllBytes(app.document().toPath()), StandardCharsets.UTF_8);
            return new GraphSession(held, GraphCreates.builder()
                    .through(through(document, loader, database).classes(classes).build())
                    .creates(CreateDocument.creates(document, settings.getBase()))
                    .build(), this::logged);
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }

    private GraphThrough.GraphThroughBuilder through(final String document, final ClassLoader loader,
            final Connection database) throws IOException {
        final GraphSending.GraphSendingBuilder sending = GraphSending.builder()
                .settings(settings)
                .wire(wire)
                .faults(faults);
        return GraphThrough.builder()
                .app(app)
                .base(settings.getBase())
                .document(document)
                .loader(loader)
                .database(database)
                .jvm(JvmSettingsRecord.latest(app.folder()))
                .given(given)
                .sending((each, path, evidence) -> sending.operation(each.operation())
                        .path(path)
                        .evidence(evidence)
                        .build())
                .log(this::logged);
    }

    private void logged(final Map<String, Object> line) {
        try {
            Files.write(new File(app.folder(), FILE).toPath(),
                    (JsonWriting.of(line) + "\n").getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException unwritten) {
            throw new UncheckedIOException(unwritten);
        }
    }
}
