package io.github.fiftieshousewife.airgap.testbench.explore.endpoints;

import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicContainer;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.TestReporter;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

// Each POST endpoint at the top level of an application a start kept running, run in isolation from each stage's
// starting rows until it succeeds. Stage 0's are saved the first time the test runs into a folder of results, on a
// fresh start, and put back in each later run into the same folder; each later stage's are made again in each run. Run
// by hand: -Pairgap.running=<loop folder>/running.json -Pairgap.results=<folder>, with -PapproveEndpoints to approve
// the outcomes in <folder>/approved after reading them in <folder>/endpoints
@EnabledIfSystemProperty(named = "airgap.running", matches = ".+")
class KeptRunningEndpointsTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);
    private static RunningApplication application;

    @BeforeAll
    static void saveStageZero() throws IOException, SQLException {
        application = new RunningApplication(new File(System.getProperty("airgap.running")), results(), TODAY);
    }

    @AfterAll
    static void close() throws SQLException {
        if (application != null) {
            application.close();
        }
    }

    @TestFactory
    Stream<DynamicContainer> eachEndpointKeepsItsApprovedOutcome(final TestReporter reporter) {
        return new EndpointTests(new File(results(), "approved"), reporter).staged(application.endpoints(),
                application::run, application.stageRows());
    }

    private static File results() {
        return new File(System.getProperty("airgap.results"));
    }
}
