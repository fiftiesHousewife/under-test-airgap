package io.github.fiftieshousewife.airgap.testbench.explore.lending.runs.endpoints;

import io.github.fiftieshousewife.airgap.testbench.explore.endpoints.EndpointTests;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Comparator;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicContainer;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.TestReporter;

// Each POST endpoint at the top level of the small lending API, run in isolation from each stage's starting rows: an
// endpoint fails if it loses the 2xx its approved outcome holds. -PapproveEndpoints approves this run's outcomes, after
// reading them in airgap-test-bench/api-explorer/build/endpoints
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
    Stream<DynamicContainer> eachEndpointKeepsItsApprovedOutcome(final TestReporter reporter) {
        return new EndpointTests(new File(System.getProperty("airgap.approvedEndpoints")), reporter)
                .staged(lending.endpoints(), lending::run, lending.stageRows());
    }
}
