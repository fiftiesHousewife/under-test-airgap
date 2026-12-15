package io.github.fiftieshousewife.airgap.mavenplugin;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.maven.plugin.MojoFailureException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The goal, run for real: each start is a JVM with the real agent, running an application compiled with these tests.
class TestBenchMojoTest {

    @Test
    void finishesForAnApplicationThatStartsReachingNothing(@TempDir final Path root)
            throws IOException, URISyntaxException {
        final TestBenchMojo goal = TestBenchRuns.goal(root, ReadyApplication.class);

        assertThatCode(goal::execute).doesNotThrowAnyException();
    }

    @Test
    void failsTheBuildNamingTheCallForAnApplicationThatReachesASystemNobodyStandsInFor(@TempDir final Path root)
            throws IOException, URISyntaxException {
        final TestBenchMojo goal = TestBenchRuns.goal(root, UnreachableApplication.class);

        assertThatThrownBy(goal::execute).isInstanceOf(MojoFailureException.class)
                .hasMessageContaining("host-lookup billing.example.invalid")
                .hasMessageContaining("this address isn't in the settings");
    }

    @Test
    void failsTheBuildWhenTheLoopStopsAfterDrawingItsBox(@TempDir final Path root)
            throws IOException, URISyntaxException {
        final TestBenchMojo goal = TestBenchRuns.goal(root, UnreachableApplication.class);
        final Path settings = root.resolve("testing/airgap-test-bench.json");
        Files.write(settings, new String(Files.readAllBytes(settings), StandardCharsets.UTF_8)
                .replace("\"lines\"", "\"steps\"").getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(goal::execute).isInstanceOf(MojoFailureException.class).hasMessageStartingWith("airgap: ");
    }

    @Test
    void finishesWithAStandInServerAnsweringWhatTheApplicationNeedsToStart(@TempDir final Path root)
            throws IOException, URISyntaxException {
        final TestBenchMojo goal = TestBenchRuns.goal(root, ServiceCallingApplication.class, TestBenchRuns.RATES);
        Files.createDirectories(root.resolve("testing/airgap-stand-ins"));
        Files.write(root.resolve("testing/airgap-stand-ins/rates.json"),
                "{\"responses\": [{\"path\": \"/api/rates\", \"body\": {\"GBP\": 1.25}}]}"
                        .getBytes(StandardCharsets.UTF_8));

        assertThatCode(goal::execute).doesNotThrowAnyException();
    }

    @Test
    void namesTheRequestAStandInServerHadNoAnswerForWhenTheStartFails(@TempDir final Path root)
            throws IOException, URISyntaxException {
        final TestBenchMojo goal = TestBenchRuns.goal(root, ServiceCallingApplication.class, TestBenchRuns.RATES);

        assertThatThrownBy(goal::execute).isInstanceOf(MojoFailureException.class)
                .hasMessageContaining("the start failed with no refused call")
                .hasMessageContaining("rates: GET /api/rates");
    }
}
