package io.github.fiftieshousewife.airgap.testbench.explore.login;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.openapi.Sent;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The login a generated test replays: the request that asked for the code, the one that sent it back with the code as
// {code} in its address and body, the code's length, the headers and the token's field; and no file once a run has no
// login, so an earlier run's isn't replayed
class RecordedLoginTest {

    @TempDir
    Path folder;

    private static Sent sent(final String address, final String body) throws IOException {
        return Sent.builder().method("POST").url(URI.create("http://localhost:8080" + address).toURL())
                .contentType("application/json").body(body).build();
    }

    @Test
    void writesTheLoginWithItsCodeAsAPlaceholderAndRemovesItOnceARunHasNone() throws IOException {
        RecordedLogin.write(folder.toFile(), Optional.of(RecordedLogin.builder()
                .asked(sent("/api/twofactor?deliveryMethod=email", ""))
                .validated(sent("/api/twofactor/validate?token=X7K2Q", "{\"otp\":\"X7K2Q\"}")).code("X7K2Q")
                .headers(List.of("X-Token")).token("token").given(List.of("3f9a0c77b2e14d6a9c01")).build()));
        final String written = Files.readString(folder.resolve(RecordedLogin.FILE), StandardCharsets.UTF_8);
        RecordedLogin.write(folder.toFile(), Optional.empty());
        assertThat(JsonText.parse(written)).isEqualTo(Map.of(
                "asked", Map.of("method", "POST", "address", "/api/twofactor?deliveryMethod=email",
                        "content_type", "application/json", "body", ""),
                "validated", Map.of("method", "POST", "address", "/api/twofactor/validate?token={code}",
                        "content_type", "application/json", "body", "{\"otp\":\"{code}\"}"),
                "code_length", 5.0, "headers", List.of("X-Token"), "token", "token", "tokens_given",
                List.of("3f9a0c77b2e14d6a9c01")));
    }

    @Test
    void removesTheLoginAnEarlierRunWrote() throws IOException {
        Files.writeString(folder.resolve(RecordedLogin.FILE), "{}");
        RecordedLogin.write(folder.toFile(), Optional.empty());
        assertThat(folder.resolve(RecordedLogin.FILE)).doesNotExist();
    }

    @Test
    @DisplayName("A request to the application kept running sends the last token the recorded login was given")
    void givesTheHeadersThatSendTheLastTokenGiven() throws IOException {
        RecordedLogin.write(folder.toFile(), Optional.of(RecordedLogin.builder()
                .asked(sent("/api/twofactor", "")).validated(sent("/api/twofactor/validate?token=X7K2Q", ""))
                .code("X7K2Q").headers(List.of("X-Token")).token("token").given(List.of("first", "last")).build()));

        assertThat(RecordedLogin.headersIn(folder.toFile())).containsExactly(Map.entry("X-Token", "last"));
    }
}
