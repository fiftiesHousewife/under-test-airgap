package io.github.fiftieshousewife.airgap.testbench.explore.endpoints;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.SavedCopies;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.SQLException;
import java.util.Collections;
import java.util.Map;
import lombok.Builder;

/**
 * One POST endpoint run in isolation from its stage's starting rows, through the explorer's own create code: every
 * stand-in database put back to the stage's saved copy, the endpoint's tries run with a salt of its own, and its folder
 * written under the results: {@code tries.jsonl}, each request, its status and its database errors, read from the SQL
 * record, and {@code outcome.json}, how it ended and, if it got no 2xx, why. {@link #STAGE_0} is the name of stage 0's
 * copy, the starting rows every POST endpoint is first run from.
 */
@Builder
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "An endpoint's folder name, made plain")
public final class EndpointRun {

    public static final String STAGE_0 = stageName(0);

    private final Operation endpoint;
    private final SavedCopies copies;
    private final File results;
    private final CreatesRun.Sender sender;
    private final File record;
    private final NotedRecord noted;
    private final Runner runner;
    private final int stage;
    @Builder.Default
    private final Map<String, String> writers = Collections.emptyMap();

    /** @param stage a stage, from 0 @return the name its starting rows are saved under */
    public static String stageName(final int stage) {
        return "stage-" + stage;
    }

    /** Runs one POST endpoint's tries, as the explorer's {@link CreatesRun} does. */
    public interface Runner {
        /**
         * @param endpoint the POST endpoint, run in isolation
         * @param sender what sends each of its requests
         * @param start the salt its markers are made from and the writers of the starting rows' tables
         * @return how its tries ended
         * @throws IOException if the application or the records can't be reached
         * @throws SQLException if a stand-in database can't be read
         */
        Next run(Operation endpoint, CreatesRun.Sender sender, RunStart start) throws IOException, SQLException;
    }

    /**
     * @return how the endpoint ended, also written to its folder
     * @throws IOException if the application or the folder can't be reached
     * @throws SQLException if a stand-in database can't be put back or read
     */
    public EndpointOutcome run() throws IOException, SQLException {
        final String name = EndpointFolders.name(endpoint.key());
        final File folder = new File(new File(results, "endpoints"), name);
        Files.createDirectories(folder.toPath());
        Files.deleteIfExists(new File(folder, "tries.jsonl").toPath());
        copies.putBack(stageName(stage));
        final TriesFile tries = TriesFile.of(sender, new File(folder, "tries.jsonl"),
                noted == null ? new NotedRecord(record) : noted);
        final Next next = runner.run(endpoint, tries, new RunStart(name, writers));
        final EndpointOutcome outcome = EndpointOutcome.of(endpoint.key(), next, tries).toBuilder().stage(stage)
                .build();
        if (outcome.hasSucceeded()) {
            copies.keep(name, stageName(stage));
        }
        Files.write(new File(folder, "outcome.json").toPath(),
                JsonWriting.of(outcome.written()).getBytes(StandardCharsets.UTF_8));
        return outcome;
    }
}
