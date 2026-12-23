package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

import com.sun.net.httpserver.HttpServer;
import io.github.fiftieshousewife.airgap.testbench.explore.graph.KeptApplication;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.runs.LendingDatabase;
import io.github.fiftieshousewife.airgap.testbench.servers.SuppressForbidden;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

// The lending API served on this machine with its database, as the test bench keeps an application running: its SQL
// record, its saved document, its start command and its project, for a run through the graph without the explorer
@SuppressForbidden("The JDK's own HTTP server, as an application under test for the explorer to reach")
final class ServedLendingApi implements AutoCloseable {

    private final Path folder;
    private final LendingApi api;
    private final LendingDatabase database;
    private final HttpServer server;

    private ServedLendingApi(final Path folder, final LendingApi api) throws IOException {
        this.folder = folder;
        this.api = api;
        Files.write(folder.resolve("api-document.json"), LendingApi.documentText().getBytes(StandardCharsets.UTF_8));
        api.startedIn(sql());
        this.database = LendingDatabase.served(api.databaseName(), folder);
        this.server = started(api, database);
    }

    // Served, or the database's server stopped if the API can't be
    private HttpServer started(final LendingApi lending, final LendingDatabase serving) throws IOException {
        try {
            final HttpServer served = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            served.createContext("/", exchange -> lending.answer(exchange, sql()));
            served.start();
            return served;
        } catch (IOException unserved) {
            serving.stop();
            throw unserved;
        }
    }

    static ServedLendingApi in(final Path folder) throws IOException {
        return new ServedLendingApi(folder, new LendingApi(folder));
    }

    String base() {
        return String.format(Locale.ROOT, "http://127.0.0.1:%d", server.getAddress().getPort());
    }

    KeptApplication kept() throws IOException {
        return KeptApplication.of(KeptApplication.Running.builder()
                .record(sql().toFile())
                .document(folder.resolve("api-document.json").toFile())
                .start(api.start())
                .project(api.project())
                .build());
    }

    @Override
    public void close() {
        server.stop(0);
        database.stop();
    }

    private Path sql() {
        return folder.resolve("calls-sql.jsonl");
    }
}
