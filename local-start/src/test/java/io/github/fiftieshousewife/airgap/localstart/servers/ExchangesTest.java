package io.github.fiftieshousewife.airgap.localstart.servers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Every request the stand-in servers are sent is logged with its answer, one JSON line each, in the order they came:
// the request's method, path, query, content type and body, the answer, and where it came from. The log starts
// afresh for each run of the loop, and a log into no file writes nothing.
@SuppressFBWarnings(value = "URLCONNECTION_SSRF_FD", justification = "The tests' own stand-in server, on loopback")
@Tag("slow")
@Tag("no-sandbox")
class ExchangesTest {

    private static final Clock NOON = Clock.fixed(Instant.parse("2024-01-15T12:00:00Z"), ZoneOffset.UTC);

    private static void post(final String url, final String json) throws IOException {
        final HttpURLConnection connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json");
        try (OutputStream out = connection.getOutputStream()) {
            out.write(json.getBytes(StandardCharsets.UTF_8));
        }
        connection.getInputStream().close();
    }

    private static List<Map<String, Object>> logged(final Path file) throws IOException {
        final List<Map<String, Object>> lines = new ArrayList<>();
        for (final String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            final Map<String, Object> fields = new LinkedHashMap<>();
            ((Map<?, ?>) JsonText.parse(line)).forEach((name, value) -> fields.put(String.valueOf(name), value));
            lines.add(fields);
        }
        return lines;
    }

    // Sends the servers a recorded request with a query, a POST with a body, one with no answer, and one built for
    private static void exchange(final Path root, final Path file) throws IOException {
        StandInServersTest.record(root, "rates", StandInServersTest.RESPONSES);
        try (StandInServers servers = StandInServers.start(LocalStartSettings.parse(StandInServersTest.SETTINGS,
                root.toFile()), Fixtures.of(root.toFile(), null), Exchanges.into(file.toFile(), NOON))) {
            final String base = servers.address("rates");
            StandInServersTest.answer(base + "/api/rates?day=today", "GET");
            post(base + "/api/quotes", "{\"amount\":10}");
            StandInServersTest.answer(base + "/api/unknown", "GET");
            servers.serve("rates", "GET /api/built", new RecordedResponses.Answer(200, "application/json", "[1]"));
            StandInServersTest.answer(base + "/api/built", "GET");
        }
    }

    @Test
    void logsEachRequestWithItsAnswerAndWhereItCameFrom(@TempDir final Path root) throws IOException {
        final Path file = Files.createDirectories(root.resolve("loop")).resolve(Exchanges.FILE);
        Files.write(file, "{\"from\":\"an earlier run\"}\n".getBytes(StandardCharsets.UTF_8));
        exchange(root, file);
        final List<Map<String, Object>> lines = logged(file);
        assertAll(
                () -> assertThat(lines).as("this run's only").hasSize(4),
                () -> assertThat(lines.get(0)).containsEntry("time", "2024-01-15T12:00:00Z")
                        .containsEntry("system", "rates").containsEntry("method", "GET")
                        .containsEntry("path", "/api/rates").containsEntry("query", "day=today")
                        .containsEntry("content_type", "application/json")
                        .containsEntry("body", "{\"GBP\":1.25}").containsEntry("answered_by", "recorded")
                        .doesNotContainKey("request_body"),
                () -> assertThat(lines.get(1)).containsEntry("request_content_type", "application/json")
                        .containsEntry("request_body", "{\"amount\":10}").containsEntry("body", "made")
                        .containsEntry("answered_by", "recorded"),
                () -> assertThat(lines.get(2)).containsEntry("path", "/api/unknown").containsEntry("body", "{}")
                        .containsEntry("answered_by", "default"),
                () -> assertThat(lines.get(3)).containsEntry("body", "[1]").containsEntry("answered_by", "built"));
    }

    @Test
    void cutsALongBodyAndLogsNothingWithoutAFile() throws IOException {
        final StringBuilder longBody = new StringBuilder();
        while (longBody.length() <= Exchanges.LONGEST) {
            longBody.append("abcdefgh");
        }
        Exchanges.none().note(Exchange.builder().system("rates").method("GET").path("/").answer(
                RecordedResponses.DEFAULT).answeredBy("default").build());
        assertAll(
                () -> assertThat(Exchanges.cut(longBody.toString())).hasSize(Exchanges.LONGEST),
                () -> assertThat(Exchanges.cut("short")).isEqualTo("short"));
    }

    @Test
    void logsNoCredentialOfARequest(@TempDir final Path root) throws IOException {
        final Path file = root.resolve(Exchanges.FILE);
        Exchanges.into(file.toFile(), NOON).note(Exchange.builder().system("rates").method("POST").path("/login")
                .query("day=today&access_token=abc123").requestBody("{\"user\":\"ann\",\"password\":\"hunter2\"}")
                .answer(RecordedResponses.DEFAULT).answeredBy("default").build());

        assertThat(logged(file).get(0)).containsEntry("query", "day=today&access_token=***")
                .containsEntry("request_body", "{\"user\":\"ann\",\"password\":\"***\"}");
    }
}
