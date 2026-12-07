package io.github.fiftieshousewife.airgap.localstart.servers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Each system's answers: by method and path, a status (200 unless given), a content type (JSON for a body given as
// JSON, plain text for one given as text) and the body; a key the format doesn't have is an error, never ignored.
class RecordedResponsesTest {

    @Test
    void readsEachAnswerByMethodAndPath() {
        final RecordedResponses responses = RecordedResponses.parse(StandInServersTest.RESPONSES.replace("}]}",
                "}, {\"path\": \"/api/list\", \"body\": [1, \"two\", true, null], \"content_type\": \"text/json\"}]}"));
        final RecordedResponses.Answer rates = responses.answer("get", "/api/rates");
        final RecordedResponses.Answer quotes = responses.answer("POST", "/api/quotes");
        final RecordedResponses.Answer list = responses.answer("GET", "/api/list");
        assertAll(
                () -> assertThat(rates.getStatus()).isEqualTo(200),
                () -> assertThat(rates.getContentType()).isEqualTo("application/json"),
                () -> assertThat(rates.getBody()).isEqualTo("{\"GBP\":1.25}"),
                () -> assertThat(quotes.getStatus()).isEqualTo(201),
                () -> assertThat(quotes.getContentType()).isEqualTo("text/plain"),
                () -> assertThat(list.getBody()).isEqualTo("[1,\"two\",true,null]"),
                () -> assertThat(list.getContentType()).isEqualTo("text/json"),
                () -> assertThat(responses.answer("GET", "/api/quotes")).isNull());
    }

    @Test
    void refusesAKeyItDoesntKnow() {
        assertAll(
                () -> assertThatThrownBy(() -> RecordedResponses.parse("{\"answers\": []}"))
                        .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("answers"),
                () -> assertThatThrownBy(() -> RecordedResponses.parse("{\"responses\": [{\"url\": \"/x\"}]}"))
                        .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("url"));
    }

    @Test
    void hasNoAnswersForASystemWithNoFile(@TempDir final Path root) throws IOException {
        StandInServersTest.record(root, "broken", "{\"responses\": 3}");
        assertAll(
                () -> assertThat(RecordedResponses.read(Fixtures.of(root.toFile(), null), "rates")
                        .answer("GET", "/")).isNull(),
                () -> assertThatThrownBy(() -> RecordedResponses.read(Fixtures.of(root.toFile(), null), "broken"))
                        .isInstanceOf(IOException.class).hasMessageContaining("broken.json isn't right"));
    }
}
