package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpExchange;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.TestApplications;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.LendingTables;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.shared.ThrownRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.testbench.servers.SuppressForbidden;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

// The lending API, its handlers run in the test's JVM over its tables in H2, each request's SQL and exceptions recorded
// as the agent records an application's, and its comparisons completed empty, as its handlers' classes aren't
// rewritten to record them; its routes listed beside the SQL record as it starts. Its own code is its package's
// classes alone, copied into a folder of the run's, and its start command's class path that folder and Gson's jar.
// The JDK's server, given no executor, serves one request at a time, so its handlers need no locks.
@SuppressForbidden("The JDK's own HTTP server's exchange, which the application answers")
public final class LendingApi implements TestApplications.Application {

    private static final String DOCUMENT_PATH = "/v3/api-docs";
    private static final String SERVES_DOCUMENT = "GET /v3/api-docs";
    private final LendingTables tables;
    private final File classes;
    private final List<String> targets;
    private final boolean onlyCreates;
    private LendingRecord record;
    private ThrownRecord thrown;
    private LendingRoutes routes;

    public LendingApi(final Path folder) throws IOException {
        this(folder, List.of(), false);
    }

    // Only the routes targeted explored after the creates, as the explore settings name them, GET /loans/{loanId};
    // with only creates, only the creates explored, to measure them
    public LendingApi(final Path folder, final List<String> targets, final boolean onlyCreates) throws IOException {
        this.targets = List.copyOf(targets);
        this.onlyCreates = onlyCreates;
        try {
            this.tables = new LendingTables("lendingapi/lendingapi.sql");
        } catch (SQLException unmade) {
            throw new IOException(unmade);
        }
        this.classes = OwnClasses.copied(OwnClasses.folderOf(LendingApi.class).toPath(),
                LendingApi.class.getPackage(), folder.resolve("lendingapi-classes")).toFile();
    }

    @Override
    public boolean createsOnly() {
        return onlyCreates;
    }

    public String databaseName() {
        return tables.databaseName();
    }

    @Override
    public void answer(final HttpExchange exchange, final Path sql) throws IOException {
        startedIn(sql);
        final String id = exchange.getRequestHeaders().getFirst(ServerFaults.ID_HEADER);
        final String route = String.format(Locale.ROOT, "%s %s", exchange.getRequestMethod(),
                exchange.getRequestURI().getPath());
        final String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        record.comparisons().serving(id);
        Answer answer = Answer.failed(500, "not.answered");
        try {
            answer = SERVES_DOCUMENT.equals(route) ? new Answer(200, documentText()) : routed(route, body, id);
        } finally {
            try {
                record.comparisons().ended(id);
            } finally {
                TestApplications.respond(exchange, answer.status(), answer.body());
            }
        }
    }

    private Answer routed(final String route, final String body, final String id) {
        return routes.handler(route)
                .map(handler -> handled(handler, body, id))
                .orElseGet(() -> Answer.failed(404, "route.not.found"));
    }

    @Override
    public String settings(final int port) {
        return JsonWriting.of(Map.of("base", String.format(Locale.ROOT, "http://127.0.0.1:%d", port),
                "start", List.of(DOCUMENT_PATH), "routes", targets));
    }

    @Override
    public List<String> start() throws IOException {
        return Arrays.asList("java", "-cp", String.join(File.pathSeparator, classes.getPath(),
                OwnClasses.folderOf(Gson.class).getPath()), LendingApi.class.getName());
    }

    @Override
    public File project() {
        return classes;
    }

    static String documentText() throws IOException {
        return TestApplications.resource(LendingApi.class, "lendingapi.json");
    }

    // Its records begun beside the SQL record, once, as the agent begins an application's as it starts
    void startedIn(final Path sql) throws IOException {
        if (routes != null) {
            return;
        }
        record = new LendingRecord(sql);
        thrown = new ThrownRecord(sql);
        routes = new LendingRoutes(tables, record);
        routes.write(sql.resolveSibling("calls-routes.jsonl"));
    }

    private Answer handled(final Function<String, String> handler, final String body, final String id) {
        try {
            return new Answer(200, handler.apply(body));
        } catch (RuntimeException failed) {
            written(id, failed);
            return Answer.of(failed);
        }
    }

    private void written(final String id, final RuntimeException failed) {
        try {
            thrown.write(id, failed);
        } catch (IOException unwritten) {
            failed.addSuppressed(unwritten);
        }
    }

}
