package io.github.fiftieshousewife.airgap.testbench.explore.login;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.openapi.Sent;
import io.github.fiftieshousewife.airgap.testbench.web.Urls;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LoginAgainTest {

    private static final String LOGIN = "{\"asked\":{\"method\":\"POST\",\"address\":\"/app/api/twofactor?via=email\","
            + "\"content_type\":\"application/json\",\"body\":\"{}\"},\"validated\":{\"method\":\"POST\","
            + "\"address\":\"/app/api/twofactor/validate?token={code}\",\"content_type\":\"application/json\","
            + "\"body\":\"{}\"},\"code_length\":5,\"headers\":[\"X-Login-Token\"],\"token\":\"token\","
            + "\"tokens_given\":[\"old\"]}";

    @Test
    @DisplayName("A login again sends back the code mailed after it asked, the new token going in the login's headers")
    void sendsBackTheMailedCodeForANewToken(@TempDir final Path folder) throws IOException {
        Files.write(folder.resolve(RecordedLogin.FILE), LOGIN.getBytes(StandardCharsets.UTF_8));
        assertThat(LoginAgain.headers(folder.toFile(), Urls.of("http://localhost:8080/app"), sent -> sent(folder,
                sent))).isEqualTo(Collections.singletonMap("X-Login-Token", "f7a1c09e2b4d4e8a"));
    }

    private static Optional<String> sent(final Path folder, final Sent sent) throws IOException {
        if (sent.getUrl().getQuery().startsWith("via")) {
            Files.write(folder.resolve("stand-in-mail.jsonl"), ("{\"time\": \"2026-12-23T01:00:00Z\", \"message\":"
                    + " \"Subject: Login\\n\\nYour token is Q7K2Z\"}\n").getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            return Optional.of("{}");
        }
        return sent.getUrl().getQuery().endsWith("Q7K2Z") ? Optional.of("{\"token\":\"f7a1c09e2b4d4e8a\"}")
                : Optional.empty();
    }
}
