package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.endpoints;

import com.sun.net.httpserver.HttpServer;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.endpoints.EndpointRun;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.CreatesOnLending;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.LendingDatabase;
import io.github.fiftieshousewife.airgap.localstart.explore.login.KeptHeaders;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.SavedCopies;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.StandInDatabases;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import io.github.fiftieshousewife.airgap.localstart.servers.Login;
import io.github.fiftieshousewife.airgap.localstart.servers.SuppressForbidden;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// The small lending API kept running for the test for each POST endpoint, as a trial application is: served over HTTP,
// its database over H2's TCP server, and stage 0's copy saved before any endpoint runs
@SuppressForbidden("The JDK's own HTTP server, as an application under test for the explorer to reach")
final class LendingEndpoints implements AutoCloseable {

    private final SmallLending lending = new SmallLending();
    private final Path folder;
    private final HttpServer api;
    private final LendingDatabase database;
    private final List<Operation> posts;
    private final SavedCopies copies;

    LendingEndpoints(final Path folder) throws IOException, SQLException {
        this.folder = folder;
        Files.createDirectories(folder.resolve("stages"));
        this.api = CreatesOnLending.served(lending, record());
        this.database = LendingDatabase.served(lending, folder);
        this.posts = CreatesOnLending.posts(api.getAddress().getPort());
        this.copies = SavedCopies.of(StandInDatabases.beside(record().toFile()), folder.resolve("stages").toFile());
        copies.save(EndpointRun.STAGE_0);
    }

    // The POST endpoints at the top level of the document, each a test
    List<Operation> endpoints() {
        return posts.stream().filter(operation -> !operation.key().contains("{")).collect(Collectors.toList());
    }

    EndpointRun run(final Operation endpoint) {
        final KeptHeaders kept = new KeptHeaders(Map.of(), Map.of());
        return EndpointRun.builder().endpoint(endpoint).copies(copies).results(folder.toFile())
                .sender((ignoredRoute, ignoredBody, sent) -> CreatesOnLending.send(sent, kept))
                .runner(this::alone).build();
    }

    private Next alone(final Operation endpoint, final CreatesRun.Sender sender, final String salt)
            throws IOException, SQLException {
        return CreatesRun.builder().creates(List.of(endpoint)).others(posts).record(record().toFile())
                .today(CreatesOnLending.TODAY).salt(salt).sender(sender).start(lending.start()).user(Login.SUBJECT)
                .faults(new ServerFaults(folder.toFile())).build().run().get(endpoint.key());
    }

    private Path record() {
        return folder.resolve("calls-sql.jsonl");
    }

    @Override
    public void close() throws SQLException {
        copies.close();
        database.stop();
        api.stop(0);
    }
}
