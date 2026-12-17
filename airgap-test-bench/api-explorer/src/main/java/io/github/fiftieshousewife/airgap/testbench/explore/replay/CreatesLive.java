package io.github.fiftieshousewife.airgap.testbench.explore.replay;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import io.github.fiftieshousewife.airgap.testbench.console.Steps;
import io.github.fiftieshousewife.airgap.testbench.explore.Explorer;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreateResults;
import io.github.fiftieshousewife.airgap.testbench.explore.login.RecordedLogin;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.SourcesLog;
import io.github.fiftieshousewife.airgap.testbench.settings.TestBenchSettings;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Runs the creates the person names again, each from its first try, against the application the test bench keeps
 * running, as a creates-only run runs them: in seconds, with no new start. The run writes where a drive writes, beside
 * the record and the agent's report; once it ends, what it wrote (its log, its sources, how each create ended and the
 * rest) is moved to {@code live/} in the loop's folder, with the console's lines, and the drive's own files are put
 * back. Run as {@code CreatesLive <project folder> <loop folder> <method> <path ending> [<method> <path ending> ...]},
 * such as {@code POST /loans}.
 */
public final class CreatesLive {

    static final String FOLDER = "live";
    private static final String CONSOLE = "console.txt";
    private static final List<String> KEPT = Arrays.asList(Explorer.LOG, SourcesLog.FILE, Explorer.BEHAVIOURS,
            CreateResults.FILE, RecordedLogin.FILE, "calls-tables.json", "prerequisite-map.json",
            "endpoint-sql-mapping.json", "value-mismatches.jsonl", "api-document.json");

    private CreatesLive() {
    }

    /**
     * @param arguments the project's folder, the loop's folder, then each create's method and the end of its path
     * @throws IOException if a file can't be read or written, or the application can't be reached
     * @throws InterruptedException if the run is stopped
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The folders the person running it names")
    public static void main(final String... arguments) throws IOException, InterruptedException {
        final File project = new File(arguments[0]);
        final File loop = new File(arguments[1]);
        final File live = new File(loop, FOLDER);
        final Explorer explorer = explorer(project, loop,
                naming(project, loop, Arrays.asList(arguments).subList(2, arguments.length)));
        emptied(live);
        final KeptFiles drive = KeptFiles.of(loop, KEPT, live);
        try {
            explorer.run();
        } finally {
            drive.putBack(live);
        }
    }

    // The explorer, running only the creates, as the loop that kept the application running would
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The record running.json in the loop names")
    private static Explorer explorer(final File project, final File loop, final ExploreSettings settings)
            throws IOException {
        StaleAgent.refuseIfBuiltSince(loop);
        final Map<?, ?> running = running(loop);
        final File live = new File(loop, FOLDER);
        return Explorer.builder().settings(settings)
                .record(new File(Values.text(running, "record", "")))
                .routes(new File(loop, "calls-routes.jsonl"))
                .log(new File(loop, Explorer.LOG))
                .project(project)
                .start(Values.texts(running, "start"))
                .progress(new Steps(line -> append(new File(live, CONSOLE), line)))
                .createsOnly(true)
                .build();
    }

    private static Map<?, ?> running(final File loop) throws IOException {
        return Values.object(JsonText.parse(read(new File(loop, "running.json"))), "running.json");
    }

    private static void emptied(final File live) throws IOException {
        Files.createDirectories(live.toPath());
        Files.deleteIfExists(new File(live, CONSOLE).toPath());
    }

    // The project's explore settings, with the routes they name being the creates to run, each a method and a path
    // ending, in pairs; the API document the loop kept, by its path in the project; and the token the loop's login by a
    // mailed code got, in the headers it goes in
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The folders the person running it names")
    static ExploreSettings naming(final File project, final File loop, final List<String> creates) throws IOException {
        final String document = Values.text(running(loop), "api_document", "");
        if (document.isEmpty()) {
            throw new IllegalArgumentException("the loop's running.json names no API document");
        }
        final Map<Object, Object> explore = new LinkedHashMap<>(Values.map(Values.object(JsonText.parse(
                read(new File(project, TestBenchSettings.FILE))), TestBenchSettings.FILE), "explore"));
        explore.put("routes", routes(creates));
        final Map<String, String> headers = new LinkedHashMap<>(Values.textMap(explore, "headers"));
        headers.putAll(RecordedLogin.headersIn(loop));
        explore.put("headers", headers);
        explore.put("openapi", project.toPath().toAbsolutePath().relativize(Paths.get(document).toAbsolutePath())
                .toString());
        return ExploreSettings.of(explore);
    }

    // Each create named as a method and a path ending, in pairs: at least one
    static List<String> routes(final List<String> creates) {
        if (creates.isEmpty() || creates.size() % 2 != 0) {
            throw new IllegalArgumentException("name each create as a method and a path ending, such as POST /loans");
        }
        final List<String> routes = new ArrayList<>();
        for (int at = 0; at < creates.size(); at += 2) {
            routes.add(creates.get(at) + " " + creates.get(at + 1));
        }
        return routes;
    }

    private static String read(final File file) throws IOException {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    private static void append(final File file, final String line) {
        try {
            Files.write(file.toPath(), (line + "\n").getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
        } catch (IOException unwritten) {
            throw new UncheckedIOException(unwritten);
        }
    }
}
