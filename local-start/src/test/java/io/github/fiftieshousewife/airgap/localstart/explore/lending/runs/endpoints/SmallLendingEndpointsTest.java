package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.endpoints;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.endpoints.ApprovedOutcomes;
import io.github.fiftieshousewife.airgap.localstart.explore.endpoints.EndpointOutcome;
import io.github.fiftieshousewife.airgap.localstart.explore.endpoints.Verdict;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Comparator;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.TestReporter;

// Each POST endpoint at the top level of the small lending API, run alone from stage 0's starting rows: an endpoint
// fails if it loses the 2xx its approved outcome holds. -PapproveEndpoints approves this run's outcomes, after reading
// them in local-start/build/endpoints
@Tag("no-sandbox")
class SmallLendingEndpointsTest {

    private static LendingEndpoints lending;

    @BeforeAll
    static void serve() throws IOException, SQLException {
        final Path folder = Path.of(System.getProperty("airgap.endpointResults"));
        if (Files.exists(folder)) {
            try (Stream<Path> written = Files.walk(folder)) {
                for (final Path each : written.sorted(Comparator.reverseOrder()).toArray(Path[]::new)) {
                    Files.delete(each);
                }
            }
        }
        lending = new LendingEndpoints(folder);
    }

    @AfterAll
    static void stop() throws SQLException {
        lending.close();
    }

    @TestFactory
    Stream<DynamicTest> eachEndpointKeepsItsApprovedOutcome(final TestReporter reporter) {
        final ApprovedOutcomes approved = new ApprovedOutcomes(
                new File(System.getProperty("airgap.approvedEndpoints")));
        final boolean approving = Boolean.getBoolean("airgap.approveEndpoints");
        return lending.endpoints().stream().map(endpoint -> DynamicTest.dynamicTest(endpoint.key(), () -> {
            final EndpointOutcome outcome = lending.run(endpoint).run();
            final Verdict verdict = approved.compare(outcome);
            if (approving) {
                approved.approve(outcome);
            }
            reporter.publishEntry(endpoint.key(), verdict + " " + outcome);
            assertThat(verdict.passes()).as("%s: %s, against the approved outcome", outcome, verdict).isTrue();
        }));
    }
}
