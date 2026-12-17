package io.github.fiftieshousewife.airgap.testbench.explore.endpoints;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicContainer;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestReporter;

/**
 * A container of dynamic tests for each stage, and in it a test for each POST endpoint not yet succeeded: run in
 * isolation from the stage's starting rows, compared with its approved outcome, and approved if the build was given
 * {@code -PapproveEndpoints}. A stage's container is made only once the stage below has run, from the rows its
 * endpoints that succeeded wrote (see {@link StageRows}); the stages end once one adds no endpoint. Shared by the test
 * on the small lending API and the test on an application kept running. {@code -Pairgap.endpoints=failed} runs only the
 * endpoints whose approved outcome holds no 2xx, and {@code -Pairgap.endpoints=<folder name>,<folder name>} only those
 * named, as their folders are; the others' approved outcomes give the stages their rows.
 */
public final class EndpointTests {

    private final ApprovedOutcomes outcomes;
    private final TestReporter reporter;

    /**
     * @param approved the folder of approved outcomes
     * @param reporter where each verdict is published
     */
    public EndpointTests(final File approved, final TestReporter reporter) {
        this.outcomes = new ApprovedOutcomes(approved);
        this.reporter = reporter;
    }

    /**
     * @param endpoints the POST endpoints
     * @param runs the run of an endpoint from a stage
     * @param rows what makes each next stage's starting rows
     * @return a container of tests for each stage
     */
    public Stream<DynamicContainer> staged(final List<Operation> endpoints,
            final StagedRuns runs, final StageRows rows) {
        final Stages stages = Stages.builder().endpoints(endpoints)
                .chosen(endpoints.stream().filter(this::chosen).collect(Collectors.toList())).outcomes(outcomes)
                .rows(rows).reporter(reporter::publishEntry).build();
        return Stream.concat(IntStream.iterate(0, stage -> stage + 1).mapToObj(stage -> container(stage, stages, runs))
                .takeWhile(Optional::isPresent).map(Optional::get), Stream.of(stages).map(this::unreached));
    }

    // Once the stages end, each endpoint that waited for the stage it is approved at, which no run reached, has lost
    // its 2xx: a stop below that stage passed only while a later stage could still run it
    private DynamicContainer unreached(final Stages stages) {
        return DynamicContainer.dynamicContainer("after the last stage", stages.left().stream()
                .map(endpoint -> DynamicTest.dynamicTest(endpoint.key(), () -> assertThat(hasSucceeded(endpoint))
                        .as("%s is approved as succeeding at a stage no run reached", endpoint.key()).isFalse())));
    }

    private boolean hasSucceeded(final Operation endpoint) throws IOException {
        return outcomes.hasSucceeded(endpoint.key());
    }

    private Optional<DynamicContainer> container(final int stage, final Stages stages,
            final StagedRuns runs) {
        final List<Operation> left = stages.left();
        if (left.isEmpty() || stage > 0 && !stages.madeRowsFor(stage)) {
            return Optional.empty();
        }
        return Optional.of(DynamicContainer.dynamicContainer("stage " + stage, left.stream()
                .map(endpoint -> DynamicTest.dynamicTest(endpoint.key(), () -> {
                    final EndpointOutcome outcome = runs.of(endpoint, stage, stages.writersBelow(stage)).run();
                    stages.ran(endpoint, outcome);
                    judge(endpoint, outcome);
                }))));
    }

    private void judge(final Operation endpoint, final EndpointOutcome outcome) throws IOException {
        final Verdict verdict = outcomes.compare(outcome);
        if (Boolean.getBoolean("airgap.approveEndpoints")) {
            outcomes.approve(outcome);
        }
        reporter.publishEntry(endpoint.key(), verdict + " " + outcome);
        assertThat(verdict.passes()).as("%s: %s, against the approved outcome", outcome, verdict).isTrue();
    }

    private boolean chosen(final Operation endpoint) {
        final String chosen = System.getProperty("airgap.endpoints", "");
        try {
            return chosen.isEmpty() || "failed".equals(chosen) && !outcomes.hasSucceeded(endpoint.key())
                    || Arrays.asList(chosen.split(",")).contains(EndpointFolders.name(endpoint.key()));
        } catch (IOException unread) {
            throw new UncheckedIOException(unread);
        }
    }
}
