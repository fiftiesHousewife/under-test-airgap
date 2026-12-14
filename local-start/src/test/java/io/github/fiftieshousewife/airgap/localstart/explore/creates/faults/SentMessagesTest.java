package io.github.fiftieshousewife.airgap.localstart.explore.creates.faults;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The messages sent out, newest first, from the mail log and from the requests an HTTP stand-in took, as an SMS
// gateway is sent a message: only a request's values holding a space, so the phone number isn't read as a code
class SentMessagesTest {

    @Test
    void readsTheMailAndTheSmsGatewaysMessagesNewestFirst(@TempDir final Path folder) throws IOException {
        Files.write(folder.resolve("stand-in-mail.jsonl"), List.of("{\"time\": \"2026-12-14T10:00:00Z\","
                + " \"message\": \"Subject: Welcome\\n\\nHello\"}"), StandardCharsets.UTF_8);
        Files.write(folder.resolve("stand-in-exchanges.jsonl"), List.of("{\"time\": \"2026-12-14T10:01:00Z\","
                + " \"request_body\": \"{\\\"to\\\": \\\"+447700900123\\\","
                + " \\\"text\\\": \\\"Your code is X7K2Q\\\"}\"}",
                "{\"time\": \"2026-12-14T10:02:00Z\", \"query\": \"to=447700900123&msg=Your+login+code+is+48K2Z\"}",
                "{\"time\": \"2026-12-14T10:03:00Z\", \"request_body\": \"{\\\"id\\\": 4}\"}"), StandardCharsets.UTF_8);
        final List<String> sent = SentMessages.newestFirst(folder.toFile());
        assertAll(
                () -> assertThat(sent).containsExactly("Your login code is 48K2Z", "Your code is X7K2Q",
                        "Subject: Welcome\n\nHello"),
                () -> assertThat(MailedWords.codesIn(sent.get(0))).containsExactly("48K2Z"));
    }
}
