package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.StandInDatabases;
import io.github.fiftieshousewife.airgap.testbench.explore.comparisons.JvmSettingsRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.login.LoginAgain;
import io.github.fiftieshousewife.airgap.testbench.explore.login.RecordedLogin;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.InAppSolver;
import io.github.fiftieshousewife.airgap.testbench.explore.record.BesideRecord;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.testbench.explore.servererrors.DriveStamp;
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
import java.time.Clock;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import lombok.Builder;

// One create run by GraphCreate, through GraphCreates, so the rows it needs are made first through the API: the
// application's classes, indexed once, its JVM's settings and the stand-in database; the requests logged, then each
// create's chain. Each create is sent logged in before its evidence starts reading the SQL record, so the login's
// queries aren't the first request's
@Builder
final class GraphCreateRun {

    static final String FILE = "graph-creates.jsonl";
    private final ExploreSettings settings;
    private final File loop;
    private final KeptApplication app;
    private final String document;
    private final String create;
    private final Map<String, Object> given;

    void run() throws IOException, SQLException {
        try (URLClassLoader loader = app.loader();
                Connection database = StandInDatabases.largest(BesideRecord.standIns(app.record()));
                InAppSolver classes = InAppSolver.loaded(app.folders(), loader)) {
            final String asked = CreateDocument.of(document, settings.getBase(), create).operation().key();
            final GraphCreates creates = GraphCreates.builder()
                    .through(through(loader, database, classes)
                            .given(Collections.singletonMap(asked, given))
                            .build())
                    .creates(CreateDocument.creates(document, settings.getBase()))
                    .build();
            creates.run(Collections.singletonList(asked));
            logged(Collections.singletonMap("chains", creates.chains()));
        }
    }

    private GraphThrough.GraphThroughBuilder through(final ClassLoader loader, final Connection database,
            final InAppSolver classes) throws IOException {
        final ServerFaults faults = new ServerFaults(app.folder(), "graph-" + DriveStamp.of(Clock.systemUTC()));
        final GraphSending.GraphSendingBuilder sending = GraphSending.builder()
                .settings(settings)
                .login(login(faults))
                .faults(faults);
        return GraphThrough.builder()
                .app(app)
                .base(settings.getBase())
                .document(document)
                .loader(loader)
                .classes(classes)
                .database(database)
                .jvm(JvmSettingsRecord.latest(app.folder()))
                .sending((each, path, evidence) -> sending.operation(each.operation())
                        .path(path)
                        .evidence(evidence)
                        .build())
                .log(this::logged);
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
