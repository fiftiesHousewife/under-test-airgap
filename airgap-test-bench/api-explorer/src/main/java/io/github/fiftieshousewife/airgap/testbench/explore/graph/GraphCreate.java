package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.testbench.explore.replay.StaleAgent;
import io.github.fiftieshousewife.airgap.testbench.explore.routes.ExploreSettings;
import io.github.fiftieshousewife.airgap.testbench.settings.TestBenchSettings;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Sends one create to the application the test bench keeps running, its body chosen from the handler's graph before the
 * first request, then edited, a request at a time, at the gates nearest where the agent's records show each request
 * threw, each gate's side read from the request's comparisons and the rows its queries found, until one gets a 2xx.
 * Each request is a line of {@code graph-creates.jsonl} in the loop's folder, the last line how the create ended, and
 * the solve's report is {@code graph-solve.log}. Run as {@code GraphCreate <project folder> <loop folder> <method>
 * <path ending> [<field>=<JSON value> ...]}, a value given being sent whatever the document's example holds, such as
 * the id of a row the create needs; a null leaves the field out.
 */
public final class GraphCreate {

    private GraphCreate() {
    }

    /**
     * @param arguments the project's folder, the loop's folder, the create's method and the end of its path, then
     *     each value given
     * @throws IOException if a file can't be read or written, or the application can't be reached
     * @throws SQLException if the stand-in database can't be read
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The folders the person running it names")
    public static void main(final String... arguments) throws IOException, SQLException {
        final File project = new File(arguments[0]);
        final File loop = new File(arguments[1]);
        StaleAgent.refuseIfBuiltSince(loop);
        final ExploreSettings settings = TestBenchSettings.read(project).getExplore();
        final KeptApplication app = KeptApplication.in(loop, project);
        GraphCreateRun.builder()
                .settings(settings)
                .loop(loop)
                .app(app)
                .create(CreateDocument.of(new String(Files.readAllBytes(app.document().toPath()),
                        StandardCharsets.UTF_8), settings.getBase(), arguments[2] + " " + arguments[3]))
                .given(given(Arrays.asList(arguments).subList(4, arguments.length)))
                .build()
                .run();
    }

    // Each value given as field=JSON, by its field
    static Map<String, Object> given(final List<String> values) {
        final Map<String, Object> given = new LinkedHashMap<>();
        for (final String value : values) {
            final int equals = value.indexOf('=');
            if (equals < 1) {
                throw new IllegalArgumentException(String.format(Locale.ROOT, "give a value as field=JSON, not %s",
                        value));
            }
            given.put(value.substring(0, equals), JsonText.parseKeepingWholeNumbers(value.substring(equals + 1)));
        }
        return given;
    }
}
