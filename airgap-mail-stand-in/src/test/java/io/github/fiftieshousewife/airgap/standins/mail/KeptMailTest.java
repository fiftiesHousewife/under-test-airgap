package io.github.fiftieshousewife.airgap.standins.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.net.ServerSocket;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

// The mail stand-in of a generated test keeps each message in memory and reads the codes in the newest; one runs on
// each port, and it decodes a quoted-printable message's text before reading it
@Tag("no-sandbox")
@SuppressFBWarnings(value = "UNENCRYPTED_SERVER_SOCKET", justification = "A socket opened and closed at once, for a"
        + " free port of this machine")
class KeptMailTest {

    private static List<String> message(final String body) {
        return List.of("EHLO app", "MAIL FROM:<app@example.invalid>", "RCPT TO:<ada@example.invalid>", "DATA",
                "Subject: Your code", "Content-Transfer-Encoding: quoted-printable", "", body, ".", "QUIT");
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    @Test
    void keepsEachMessageAndReadsTheCodesInTheNewest() throws IOException {
        final int port = freePort();
        try (KeptMail mail = KeptMail.on(port)) {
            final List<String> before = mail.newestCodes();
            SmtpClient.send("smtp://127.0.0.1:" + port, message("Your code is 482913"));
            SmtpClient.send("smtp://127.0.0.1:" + port, message("Your new code is =\r\nX7K2Q, valid for 5 minutes"));
            assertAll(
                    () -> assertThat(before).isEmpty(),
                    () -> assertThat(KeptMail.on(port)).isSameAs(mail),
                    () -> assertThat(KeptMail.running()).contains(mail),
                    () -> assertThat(mail.count()).isEqualTo(2),
                    () -> assertThat(mail.newestCodes()).containsExactly("X7K2Q"));
        }
    }
}
