package io.github.fiftieshousewife.airgap.localstart.explore.endpoints;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.io.File;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestReporter;

/**
 * A dynamic test for each POST endpoint: run alone, compared with its approved outcome, and approved if the build
 * was given {@code -PapproveEndpoints}. Shared by the test on the small lending API and the test on an application
 * kept running.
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
     * @param endpoints the POST endpoints, each a test
     * @param runs the run of each endpoint
     * @return the tests
     */
    public Stream<DynamicTest> of(final List<Operation> endpoints, final Function<Operation, EndpointRun> runs) {
        final boolean approving = Boolean.getBoolean("airgap.approveEndpoints");
        return endpoints.stream().map(endpoint -> DynamicTest.dynamicTest(endpoint.key(), () -> {
            final EndpointOutcome outcome = runs.apply(endpoint).run();
            final Verdict verdict = outcomes.compare(outcome);
            if (approving) {
                outcomes.approve(outcome);
            }
            reporter.publishEntry(endpoint.key(), verdict + " " + outcome);
            assertThat(verdict.passes()).as("%s: %s, against the approved outcome", outcome, verdict).isTrue();
        }));
    }
}
