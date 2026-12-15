package io.github.fiftieshousewife.airgap.localstart.servers.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.StandIn;
import io.github.fiftieshousewife.airgap.localstart.StandIns;
import io.github.fiftieshousewife.airgap.localstart.databases.DatabaseServers;
import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
import io.github.fiftieshousewife.airgap.localstart.servers.Exchanges;
import io.github.fiftieshousewife.airgap.localstart.servers.StandInServers;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.standins.mail.SmtpClient;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A system whose approach is mail-server gets an SMTP server on the loopback address that takes every message, with
// any login, and notes each in stand-in-mail.jsonl; its host setting points at the server, and the port setting
// beside it gets the server's port.
@Tag("no-sandbox")
class MailServersTest {

    private static final String SETTINGS = "{\"systems\": [{\"id\": \"mail\", \"addresses\":"
            + " [\"smtp://smtp.example.invalid:587\"], \"approach\": \"mail-server\","
            + " \"settings\": [\"spring.mail.host\"]}]}";

    @Test
    void takesAMessageAndNotesItWithItsSenderRecipientsAndSubject(@TempDir final Path root) throws IOException {
        try (StandInServers servers = started(root)) {
            final List<String> replies = SmtpClient.send(servers.address("mail"), List.of("EHLO app",
                    "AUTH PLAIN AGFwcABzZWNyZXQ=", "MAIL FROM:<app@example.invalid> SIZE=120",
                    "RCPT TO:<ada@example.invalid>", "DATA", "Subject: Your code", "", "Your code is 482913",
                    "..a line that began with a dot", ".", "QUIT"));
            final Map<?, ?> noted = (Map<?, ?>) JsonText.parse(Files.readAllLines(root.resolve(MailServers.LOG),
                    StandardCharsets.UTF_8).get(0));
            assertAll(
                    () -> assertThat(replies).contains("235 Authentication successful", "221 Bye"),
                    () -> assertThat(noted.get("system")).isEqualTo("mail"),
                    () -> assertThat(noted.get("from")).isEqualTo("app@example.invalid"),
                    () -> assertThat(noted.get("to")).isEqualTo(List.of("ada@example.invalid")),
                    () -> assertThat(noted.get("subject")).isEqualTo("Your code"),
                    () -> assertThat(noted.get("message")).isEqualTo(
                            "Subject: Your code\n\nYour code is 482913\n.a line that began with a dot\n"));
        }
    }

    @Test
    void pointsTheHostSettingAndThePortBesideItAtTheServerAndTrustsItsCertificate(@TempDir final Path root)
            throws IOException {
        try (StandInServers servers = started(root)) {
            final Map<String, StandIn> written = new StandIns(LocalStartSettings.parse(SETTINGS, root.toFile()),
                    servers, DatabaseServers.none()).firstPass();
            final int port = URI.create(servers.address("mail")).getPort();
            assertAll(
                    () -> assertThat(servers.address("mail")).matches("smtp://127\\.0\\.0\\.1:[0-9]+"),
                    () -> assertThat(written.get("spring.mail.host").getValue()).isEqualTo("127.0.0.1"),
                    () -> assertThat(written.get("spring.mail.port").getValue()).isEqualTo(String.valueOf(port)),
                    () -> assertThat(written.get("spring.mail.properties.mail.smtp.ssl.trust").getValue())
                            .isEqualTo("127.0.0.1"),
                    () -> assertThat(servers.ports()).contains(port));
        }
    }

    @Test
    void listensOnALocalAddressNoSettingPointsAtWithoutOfferingStartTls(@TempDir final Path root) throws IOException {
        final int port = freePort();
        final String settings = String.format(Locale.ROOT, "{\"systems\": [{\"id\": \"mail\", \"addresses\":"
                + " [\"localhost:%d\"], \"approach\": \"mail-server\"}]}", port);
        try (StandInServers servers = StandInServers.start(LocalStartSettings.parse(settings, root.toFile()),
                Fixtures.of(root.toFile(), null), Exchanges.into(root.resolve(Exchanges.FILE).toFile(),
                        Clock.systemUTC()))) {
            final List<String> replies = SmtpClient.send(servers.address("mail"), List.of("EHLO app", "QUIT"));
            assertAll(
                    () -> assertThat(URI.create(servers.address("mail")).getPort()).isEqualTo(port),
                    () -> assertThat(replies).contains("221 Bye").doesNotContain("250-STARTTLS"));
        }
    }

    @SuppressFBWarnings(value = "UNENCRYPTED_SERVER_SOCKET", justification = "Opened only to find a free port")
    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        }
    }

    static StandInServers started(final Path root) throws IOException {
        return StandInServers.start(LocalStartSettings.parse(SETTINGS, root.toFile()), Fixtures.of(root.toFile(),
                null), Exchanges.into(root.resolve(Exchanges.FILE).toFile(), Clock.systemUTC()));
    }
}
