package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.StandInDatabases;
import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.JvmSettingsRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.login.LoginAgain;
import io.github.fiftieshousewife.airgap.testbench.explore.login.RecordedLogin;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Choice;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.GraphSolve;
import io.github.fiftieshousewife.airgap.testbench.explore.record.BesideRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.replay.ReplaySending;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.DriveStamp;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.ServerFaults;
import io.github.fiftieshousewife.airgap.testbench.openapi.Sent;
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
import java.util.Optional;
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
        final ServerFaults faults = new ServerFaults(app.folder(), "graph-" + DriveStamp.of(Clock.systemUTC()));
        final Map<String, String> login = login(faults);
        final RequestEvidence evidence = new RequestEvidence(solve, app.record(), database);
        final GraphLoop.Ended ended = GraphLoop.builder()
                .sending(sending(evidence, faults, login))
                .near(NearEdits.builder()
                        .solve(solve)
                        .evidence(evidence)
                        .shapes(create.shapes())
                        .log(this::logged)
                        .build())
                .log(this::logged)
                .build()
                .run(first);
        loggedEnd(ended);
    }

    private void loggedEnd(final GraphLoop.Ended ended) {
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("ended", ended.getSent().getStatus());
        line.put("body", ended.getBody());
        line.put("response", ended.getSent().getResponse());
        logged(line);
    }

    // The sending, logged in before the evidence starts reading the SQL record, so the login's queries aren't the
    // first request's
    private GraphSending sending(final RequestEvidence evidence, final ServerFaults faults,
            final Map<String, String> login) {
        return GraphSending.builder()
                .operation(create.operation())
                .settings(settings)
                .login(login)
                .path(create.pathValues(given))
                .faults(faults)
                .evidence(evidence)
                .build();
    }

    // The settings' headers and the recorded login's token, the login done again, as the application may have started
    // again since the token was given; the token recorded where the login gets none
    private Map<String, String> login(final ServerFaults faults) throws IOException {
        final Map<String, String> login = new LinkedHashMap<>(settings.getHeaders());
        final Map<String, String> again = LoginAgain.headers(loop, settings.getBase(), sent -> loginSent(sent, faults));
        login.putAll(again.isEmpty() ? RecordedLogin.headersIn(loop) : again);
        return login;
    }

    private Optional<String> loginSent(final Sent sent, final ServerFaults faults) throws IOException {
        if (!settings.allows(sent.getUrl())) {
            return Optional.empty();
        }
        final ReplaySending.Response response = ReplaySending.send(sent, settings.getHeaders(), faults.nextId());
        return response.getStatus() / 100 == 2 ? Optional.of(response.getBody()) : Optional.empty();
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
