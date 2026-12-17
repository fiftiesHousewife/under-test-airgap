package io.github.fiftieshousewife.airgap.testbench.explore.replay;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.Collections;
import java.util.Locale;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StaleAgentTest {

    private static final Instant APPLICATION_STARTED = Instant.parse("2026-12-17T13:28:00Z");

    @TempDir
    Path folder;

    @Test
    @DisplayName("A run is refused when the agent's jar was written after the application started on it")
    void refusesAnAgentBuiltAfterTheStart() throws IOException {
        started(APPLICATION_STARTED.plusSeconds(3600));
        assertThatThrownBy(() -> StaleAgent.refuseIfBuiltSince(folder.toFile()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("start the application again");
    }

    @Test
    @DisplayName("A run goes ahead on the agent the application started with")
    void goesAheadOnTheAgentItStartedWith() throws IOException {
        started(APPLICATION_STARTED);
        assertThatCode(() -> StaleAgent.refuseIfBuiltSince(folder.toFile())).doesNotThrowAnyException();
    }

    private void started(final Instant jarWritten) throws IOException {
        final Path jar = Files.write(folder.resolve("airgap-agent.jar"), new byte[] {1});
        Files.setLastModifiedTime(jar, FileTime.from(jarWritten));
        Files.write(folder.resolve(StaleAgent.RUN_FILE), Collections.singletonList(String.format(Locale.ROOT,
                "{\"mode\":\"refuse\",\"agent_jar\":\"%s\",\"agent_built\":\"%s\"}", jar, APPLICATION_STARTED)),
                StandardCharsets.UTF_8);
    }
}
