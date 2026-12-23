package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.StandInDatabases;
import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.JvmSettingsRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.login.RecordedLogin;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Choice;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.GraphSolve;
import io.github.fiftieshousewife.airgap.testbench.explore.record.BesideRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.DriveStamp;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Builder;

// One create run by GraphCreate: the solve over the handler's graph, with the application's classes, its JVM's
// settings and the stand-in database; the first body chosen from the graph; then the loop of requests, logged
@Builder
final class GraphCreateRun {

    static final String FILE = "graph-creates.jsonl";
    private static final int MOST_ROUTES = 8;
    private final ExploreSettings settings;
    private final File loop;
    private final KeptApplication app;
    private final CreateDocument create;
    private final Map<String, Object> given;

    void run() throws IOException, SQLException {
        try (URLClassLoader loader = app.loader();
                Connection database = StandInDatabases.largest(BesideRecord.standIns(app.record()));
                PrintStream report = new PrintStream(new FileOutputStream(new File(loop, "graph-solve.log")), true,
                        StandardCharsets.UTF_8.name());
                GraphSolve solve = GraphSolve.of(app.call(create, settings.getBase(), loader), app.folders(), report)) {
            solve.judgeWith(JvmSettingsRecord.latest(app.folder()));
            solve.readRowsFrom(database);
            final Map<String, Object> example = create.example(given);
            solve.startFrom(example);
            final List<Choice> chosen = solve.chosen(example, MOST_ROUTES);
            sent(solve, database, chosen.isEmpty() ? example : chosen.get(0).getBody());
        }
    }

    private void sent(final GraphSolve solve, final Connection database, final Map<String, Object> first)
            throws IOException {
        final RequestEvidence evidence = new RequestEvidence(solve, app.record(), database);
        final GraphLoop.Ended ended = GraphLoop.builder()
                .sending(sending(evidence))
                .near(new NearEdits(solve, evidence))
                .log(this::logged)
                .build()
                .run(first);
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("ended", ended.getSent().getStatus());
        line.put("body", ended.getBody());
        line.put("response", ended.getSent().getResponse());
        logged(line);
    }

    private GraphSending sending(final RequestEvidence evidence) throws IOException {
        final Map<String, String> login = new LinkedHashMap<>(settings.getHeaders());
        login.putAll(RecordedLogin.headersIn(loop));
        return GraphSending.builder()
                .operation(create.operation())
                .settings(settings)
                .login(login)
                .path(create.pathValues(given))
                .faults(new ServerFaults(app.folder(), "graph-" + DriveStamp.of(Clock.systemUTC())))
                .evidence(evidence)
                .build();
    }

    private void logged(final Map<String, Object> line) {
        try {
            Files.write(new File(loop, FILE).toPath(), (JsonWriting.of(line) + "\n").getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException unwritten) {
            throw new UncheckedIOException(unwritten);
        }
    }
}
