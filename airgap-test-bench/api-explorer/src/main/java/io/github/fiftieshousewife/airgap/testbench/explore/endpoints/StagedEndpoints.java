package io.github.fiftieshousewife.airgap.testbench.explore.endpoints;

import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import lombok.Builder;

/**
 * Each POST endpoint run in isolation from stage 0's starting rows, then each that stopped from each next stage's, made
 * from the rows those that succeeded wrote, until a stage adds none, as the test for each POST endpoint runs them; so
 * no endpoint's result depends on which ran before it. A stage after one with a success is always made, so the last
 * stage's starting rows hold the rows of every endpoint that succeeded. Each stage's copy is put back before each
 * endpoint runs; the reporter is told how each next stage's starting rows were made.
 */
@Builder
public final class StagedEndpoints {

    private final List<Operation> endpoints;
    private final StagedRuns runs;
    private final StageRows rows;
    private final BiConsumer<String, String> reporter;
    private int reached;

    /**
     * @return how each endpoint ended, at the last stage it ran from
     * @throws IOException if the application or the copies can't be reached
     * @throws SQLException if a stand-in database can't be put back or read
     */
    public Map<String, EndpointOutcome> run() throws IOException, SQLException {
        final Stages stages = Stages.builder().endpoints(endpoints).chosen(endpoints)
                .outcomes(new ApprovedOutcomes(new File("none-approved"))).rows(rows).reporter(reporter).build();
        final Map<String, EndpointOutcome> ended = new LinkedHashMap<>();
        reached = 0;
        for (int stage = 0; stage == 0 || stages.madeRowsFor(stage); stage++) {
            reached = stage;
            for (final Operation endpoint : stages.left()) {
                final EndpointOutcome outcome = runs.of(endpoint, stage, stages.writersBelow(stage)).run();
                stages.ran(endpoint, outcome);
                ended.put(endpoint.key(), outcome);
            }
        }
        return ended;
    }

    /** @return the last stage whose starting rows were made: they hold the rows of every endpoint that succeeded */
    public int lastStage() {
        return reached;
    }
}
