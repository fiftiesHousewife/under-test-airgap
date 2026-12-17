package io.github.fiftieshousewife.airgap.testbench.explore.lending.runs.endpoints;

import com.sun.net.httpserver.HttpServer;
import io.github.fiftieshousewife.airgap.testbench.explore.endpoints.IsolatedRuns;
import io.github.fiftieshousewife.airgap.testbench.explore.endpoints.NumberedRuns;
import io.github.fiftieshousewife.airgap.testbench.explore.endpoints.EndpointRun;
import io.github.fiftieshousewife.airgap.testbench.explore.endpoints.StageRows;
import io.github.fiftieshousewife.airgap.testbench.explore.endpoints.HttpSender;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.SmallLending;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.runs.CreatesOnLending;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.runs.LendingDatabase;
import io.github.fiftieshousewife.airgap.testbench.explore.login.KeptHeaders;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.SavedCopies;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.StandInDatabases;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import io.github.fiftieshousewife.airgap.testbench.servers.Login;
import io.github.fiftieshousewife.airgap.testbench.servers.SuppressForbidden;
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
    private final IsolatedRuns runs;

    LendingEndpoints(final Path folder) throws IOException, SQLException {
        this.folder = folder;
        Files.createDirectories(folder.resolve("stages"));
        this.api = CreatesOnLending.served(lending, record());
        try {
            this.database = LendingDatabase.served(lending, folder);
            this.posts = CreatesOnLending.posts(api.getAddress().getPort());
            this.copies = SavedCopies.of(StandInDatabases.beside(record().toFile()),
                    folder.resolve("stages").toFile());
            copies.save(EndpointRun.STAGE_0);
        } catch (IOException | SQLException | RuntimeException unstarted) {
            api.stop(0);
            throw unstarted;
        }
        final KeptHeaders kept = new KeptHeaders(Map.of(), Map.of());
        this.runs = IsolatedRuns.builder().nextRun(new NumberedRuns())
                .posts(posts).record(record().toFile()).today(CreatesOnLending.TODAY)
                .start(lending.start()).user(Login.SUBJECT).copies(copies).results(folder.toFile())
                .sender(new HttpSender(kept::all)).build();
    }

    // The POST endpoints at the top level of the document, each a test
    List<Operation> endpoints() {
        return posts.stream().filter(operation -> !operation.key().contains("{")).collect(Collectors.toList());
    }

    EndpointRun run(final Operation endpoint, final int stage, final Map<String, String> writers) {
        return runs.of(endpoint, stage, writers);
    }

    StageRows stageRows() {
        return runs.stageRows();
    }

    private Path record() {
        return folder.resolve("calls-sql.jsonl");
    }

    @Override
    public void close() throws SQLException {
        try {
            copies.close();
        } finally {
            database.stop();
            api.stop(0);
        }
    }
}
