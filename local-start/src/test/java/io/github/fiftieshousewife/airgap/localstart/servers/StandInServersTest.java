package io.github.fiftieshousewife.airgap.localstart.servers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.StandIns;
import io.github.fiftieshousewife.airgap.localstart.StandInsTest;
import io.github.fiftieshousewife.airgap.localstart.databases.DatabaseServers;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A system whose stand-in approach is recorded-responses gets a server on the loopback address, answering what is
 * recorded for it, and an empty JSON object to anything else, which it notes; its setting points at the server.
 */
@SuppressFBWarnings(value = "URLCONNECTION_SSRF_FD", justification = "The tests' own stand-in server, on loopback")
public class StandInServersTest {

    public static final String SETTINGS = "{\"systems\": [{\"id\": \"rates\", \"addresses\": "
            + "[\"https://rates.example.invalid/api\"], \"approach\": \"recorded-responses\", "
            + "\"settings\": [\"rates.url\"]}]}";
    public static final String RESPONSES = "{\"responses\": [{\"path\": \"/api/rates\", \"body\": {\"GBP\": 1.25}},"
            + " {\"method\": \"POST\", \"path\": \"/api/quotes\", \"status\": 201, \"body\": \"made\"}]}";

    public static void record(final Path root, final String system, final String responses) throws IOException {
        final Path folder = Files.createDirectories(root.resolve(RecordedResponses.FOLDER));
        Files.write(folder.resolve(system + ".json"), responses.getBytes(StandardCharsets.UTF_8));
    }

    public static String answer(final String url, final String method) throws IOException {
        final HttpURLConnection connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
        connection.setRequestMethod(method);
        try (InputStream body = connection.getInputStream()) {
            final ByteArrayOutputStream read = new ByteArrayOutputStream();
            for (int b = body.read(); b >= 0; b = body.read()) {
                read.write(b);
            }
            return connection.getResponseCode() + " " + connection.getContentType() + " "
                    + new String(read.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void answersWhatIsRecordedAndAnEmptyObjectToAnythingElse(@TempDir final Path root) throws IOException {
        record(root, "rates", RESPONSES);
        try (StandInServers servers = StandInServers.start(LocalStartSettings.parse(SETTINGS, root.toFile()),
                root.toFile())) {
            final String base = servers.address("rates");
            assertAll(
                    () -> assertThat(base).matches("http://127\\.0\\.0\\.1:[0-9]+"),
                    () -> assertThat(answer(base + "/api/rates?day=today", "GET"))
                            .isEqualTo("200 application/json {\"GBP\":1.25}"),
                    () -> assertThat(answer(base + "/api/quotes", "POST")).isEqualTo("201 text/plain made"),
                    () -> assertThat(answer(base + "/api/unknown", "GET")).isEqualTo("200 application/json {}"),
                    () -> assertThat(servers.unanswered()).containsExactly("rates: GET /api/unknown"),
                    () -> assertThat(servers.address("nobody")).isNull());
        }
    }

    @Test
    void pointsTheSystemsSettingAtItsServerWithThePathOfItsAddress(@TempDir final Path root) throws IOException {
        try (StandInServers servers = StandInServers.start(LocalStartSettings.parse(SETTINGS, root.toFile()),
                root.toFile())) {
            final StandIns standIns = new StandIns(LocalStartSettings.parse(SETTINGS, root.toFile()), servers,
                    DatabaseServers.none());
            assertThat(standIns.firstPass().get("rates.url").getValue()).isEqualTo(servers.address("rates") + "/api");
        }
    }

    @Test
    void stopsWhenTheLoopEnds(@TempDir final Path root) throws IOException {
        final String base;
        try (StandInServers servers = StandInServers.start(LocalStartSettings.parse(SETTINGS, root.toFile()),
                root.toFile())) {
            base = servers.address("rates");
        }
        assertThatThrownBy(() -> answer(base + "/api/rates", "GET")).isInstanceOf(ConnectException.class);
    }

    @Test
    void startsNothingForSystemsThatDontNeedAServer(@TempDir final Path root) throws IOException {
        try (StandInServers servers = StandInServers.start(LocalStartSettings.parse(StandInsTest.SETTINGS,
                root.toFile()), root.toFile())) {
            assertAll(
                    () -> assertThat(servers.address("orders")).isNull(),
                    () -> assertThat(servers.unanswered()).isEmpty(),
                    () -> assertThat(StandInServers.none().unanswered()).isEmpty());
        }
    }
}
