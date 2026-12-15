package io.github.fiftieshousewife.airgap.localstart.explore.replay;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import io.github.fiftieshousewife.airgap.localstart.explore.TestApplications;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.CreatesOnLending;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// A try the explorer logged is sent again by its id, as it was and with a value changed, to the application kept
// running: each replay's status, response and values are a line of replays.jsonl
@Tag("no-sandbox")
@Timeout(60)
class ReplayTryTest {

    @Test
    void sendsATryAgainWithAValueChanged(@TempDir final Path project) throws IOException {
        final Path loop = Files.createDirectories(project.resolve("build/airgap/local-start"));
        final HttpServer api = CreatesOnLending.served(new SmallLending(), loop.resolve("calls-sql.jsonl"));
        try {
            loggedTry(project, loop, api.getAddress().getPort());
            ReplayTry.main(project.toString(), loop.toString(), "5");
            ReplayTry.main(project.toString(), loop.toString(), "5", "type=2");
        } finally {
            api.stop(0);
        }
        final List<String> replays = Files.readAllLines(loop.resolve("replays.jsonl"), StandardCharsets.UTF_8);
        assertThat(replays).satisfiesExactly(
                first -> assertThat(first).contains("\"replayed\":\"5\"", "\"type\":\"7\"", "\"status\":404"),
                second -> assertThat(second).contains("\"type\":\"2\"", "\"status\":200"));
    }

    // The settings with the mock's address, the API document the loop saves, and a try of templates' with a type its
    // code doesn't take, logged as the explorer logs it
    private static void loggedTry(final Path project, final Path loop, final int port) throws IOException {
        Files.createDirectories(project.resolve("testing"));
        Files.writeString(project.resolve("testing/airgap-local-start.json"), String.format(Locale.ROOT,
                "{\"explore\": {\"base\": \"http://localhost:%d/\"}}", port));
        Files.writeString(loop.resolve("api-document.json"),
                TestApplications.resource(SmallLending.class, "small-lending.json"));
        Files.writeString(loop.resolve("explore.jsonl"), "{\"method\":\"POST\",\"path\":\"/api/templates\","
                + "\"values\":{\"name\":\"Welcome\",\"text\":\"Hello\",\"type\":\"7\",\"entity\":\"0\"},"
                + "\"status\":404,\"request_id\":\"5\"}\n");
    }
}
