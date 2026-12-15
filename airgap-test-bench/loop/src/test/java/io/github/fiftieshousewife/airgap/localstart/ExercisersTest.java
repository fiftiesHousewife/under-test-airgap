package io.github.fiftieshousewife.airgap.localstart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.sun.net.httpserver.HttpServer;
import io.github.fiftieshousewife.airgap.localstart.servers.SuppressForbidden;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// With both an exercise and explore set, the loop runs the exercise, then the explorer, in the same start, each with
// its own log, so the explorer's pages show what the exercise made; with neither, it runs nothing.
@SuppressForbidden("The JDK's own HTTP server, as an application under test for the explorer to reach")
@Tag("slow")
@Tag("no-sandbox")
class ExercisersTest {

    @Test
    void runsTheExerciseThenTheExplorer(@TempDir final Path folder) throws IOException, InterruptedException {
        final List<String> seen = new CopyOnWriteArrayList<>();
        final HttpServer application = application(folder, seen);
        try {
            exercisers(folder, "{\"exercise\": [\"sh\", \"-c\", \"echo exercised; touch made\"], \"explore\":"
                    + " {\"base\": \"http://127.0.0.1:" + application.getAddress().getPort() + "\","
                    + " \"requests_per_route\": 1, \"patience_per_route\": 1}}").inTurn().run();
        } finally {
            application.stop(0);
        }
        assertAll(
                () -> assertThat(seen).isNotEmpty().containsOnly("made"),
                () -> assertThat(folder.resolve("exercise.log")).content().contains("exercised"),
                () -> assertThat(folder.resolve("explore.jsonl")).content().contains("\"path\":\"/\"", "\"summary\""));
    }

    @Test
    void runsNothingWithNeitherSet(@TempDir final Path folder) throws IOException {
        assertThat(exercisers(folder, "{}").inTurn()).isNull();
    }

    // An application that notes, for each request, whether the exercise had made its file by then
    private static HttpServer application(final Path folder, final List<String> seen) throws IOException {
        final HttpServer application = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        application.createContext("/", exchange -> {
            seen.add(Files.exists(folder.resolve("made")) ? "made" : "missing");
            final byte[] body = "<html></html>".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        application.start();
        return application;
    }

    private static Exercisers exercisers(final Path folder, final String settings) throws IOException {
        return inFolder(folder, settings).build();
    }

    static Exercisers.ExercisersBuilder inFolder(final Path folder, final String settings) throws IOException {
        return Exercisers.builder().settings(LocalStartSettings.parse(settings, folder.toFile())).root(folder.toFile())
                .folder(folder.toFile()).report(folder.resolve("calls.jsonl").toFile())
                .files(Collections.emptyList());
    }
}
