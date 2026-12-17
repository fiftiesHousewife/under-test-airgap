package io.github.fiftieshousewife.airgap.testbench.explore.endpoints;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.login.RecordedLogin;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.SavedCopies;
import io.github.fiftieshousewife.airgap.testbench.explore.tables.StandInDatabases;
import io.github.fiftieshousewife.airgap.testbench.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.testbench.openapi.GivenBody;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import io.github.fiftieshousewife.airgap.testbench.settings.TestBenchSettings;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * An application a start kept running, as its {@code running.json} describes it: its POST endpoints from the API
 * document the loop kept, its explore settings, and stage 0's copy of its stand-in databases: saved when this is first
 * made for a folder of results, on a fresh start, and reused by every later run into the same folder.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The files running.json holds, which the loop wrote")
public final class RunningApplication implements AutoCloseable {

    private final Map<?, ?> running;
    private final ExploreSettings settings;
    private final List<Operation> posts;
    private final SavedCopies copies;
    private final IsolatedRuns runs;

    /**
     * @param file the application's {@code running.json}
     * @param results where the endpoints' folders and the stages' copies are written
     * @param today the date the tries' dates are made from, the same in every run
     * @throws IOException if a file can't be read
     * @throws SQLException if a stand-in database can't be reached or saved
     */
    public RunningApplication(final File file, final File results, final LocalDate today)
            throws IOException, SQLException {
        this.running = Values.object(JsonText.parse(text(file)), file.getName());
        final File settingsFile = new File(Values.text(running, "settings", ""));
        this.settings = TestBenchSettings.read(settingsFile.getParentFile().getParentFile()).getExplore();
        this.posts = GivenBody.applied(ApiDocument.operations(text(new File(Values.text(running, "api_document",
                ""))), settings.getBase()), settings.getBodies()).stream()
                .filter(operation -> operation.key().startsWith("POST ")).collect(Collectors.toList());
        final File stages = new File(results, "stages");
        Files.createDirectories(stages.toPath());
        final Map<String, String> loginHeaders = RecordedLogin.headersIn(record().getParentFile());
        this.copies = SavedCopies.of(StandInDatabases.beside(record()), stages);
        if (!copies.isSaved(EndpointRun.STAGE_0)) {
            copies.save(EndpointRun.STAGE_0);
        }
        this.runs = IsolatedRuns.builder().nextRun(new AtomicInteger()::incrementAndGet)
                .posts(posts).record(record()).today(today).copies(copies).results(results)
                .start(Values.texts(running, "start")).user(Values.text(running, "user", null))
                .sender(new HttpSender(() -> withLogin(settings.getHeaders(), loginHeaders))).build();
    }

    /** @return the POST endpoints at the top level of the document, each a test */
    public List<Operation> endpoints() {
        return posts.stream().filter(operation -> !operation.key().contains("{")).collect(Collectors.toList());
    }

    /**
     * @param endpoint a POST endpoint
     * @param stage the stage whose starting rows it runs from
     * @param writers the create that wrote each table's rows in those starting rows, by table
     * @return its isolated run
     */
    public EndpointRun run(final Operation endpoint, final int stage, final Map<String, String> writers) {
        return runs.of(endpoint, stage, writers);
    }

    /** @return what makes each next stage's starting rows */
    public StageRows stageRows() {
        return runs.stageRows();
    }

    // The settings' headers, and those that send the token of the login by a mailed code the loop recorded, if any
    private static Map<String, String> withLogin(final Map<String, String> headers, final Map<String, String> login) {
        final Map<String, String> all = new LinkedHashMap<>(headers);
        all.putAll(login);
        return all;
    }

    private File record() {
        return new File(Values.text(running, "record", ""));
    }

    private static String text(final File file) throws IOException {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    @Override
    public void close() throws SQLException {
        copies.close();
    }
}
