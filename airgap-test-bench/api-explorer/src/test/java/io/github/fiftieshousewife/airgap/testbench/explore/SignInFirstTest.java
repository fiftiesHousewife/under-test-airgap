package io.github.fiftieshousewife.airgap.testbench.explore;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpExchange;
import io.github.fiftieshousewife.airgap.testbench.servers.SuppressForbidden;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// The explorer signs in before anything with the login the settings hold, and keeps that sign-in as its first
// behaviour, so the test of a behaviour sent before it tried the login's route itself signs in first too
@Tag("no-sandbox")
class SignInFirstTest {

    @Test
    void keepsTheSignInTheSettingsHoldAsItsFirstBehaviour(@TempDir final Path folder)
            throws IOException, InterruptedException {
        TestApplications.explore(folder, null, new SignedIn());
        final Map<?, ?> read = (Map<?, ?>) JsonText.parse(new String(Files.readAllBytes(
                folder.resolve(Explorer.BEHAVIOURS)), StandardCharsets.UTF_8));
        final Map<?, ?> first = (Map<?, ?>) ((List<?>) read.get("behaviours")).get(0);
        assertThat(first.get("method") + " " + first.get("address")).isEqualTo("POST /login.action");
    }

    // The small application, its login named in the settings
    @SuppressForbidden("The JDK's own HTTP server, as an application under test for the explorer to reach")
    private static final class SignedIn implements TestApplications.Application {

        private final SmallApplication application = new SmallApplication();

        @Override
        public void answer(final HttpExchange exchange, final Path record) throws IOException {
            application.answer(exchange, record);
        }

        @Override
        public String settings(final int port) {
            final Map<Object, Object> settings = new LinkedHashMap<>((Map<?, ?>) JsonText.parse(
                    application.settings(port)));
            final Map<String, Object> login = new LinkedHashMap<>();
            login.put("path", "/login.action");
            login.put("fields", Arrays.asList("username", "password"));
            settings.put("login", login);
            return JsonWriting.of(settings);
        }
    }
}
