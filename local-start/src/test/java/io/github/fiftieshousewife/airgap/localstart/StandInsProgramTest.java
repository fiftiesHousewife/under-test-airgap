package io.github.fiftieshousewife.airgap.localstart;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A program the start ran can't be stood in for: the loop says to turn off what starts it, not to add a system.
// Found by the JHipster sample's trial, whose Spring Boot started docker for its Docker Compose support.
class StandInsProgramTest {

    @Test
    void saysToTurnOffWhatStartsAProgram(@TempDir final Path folder) throws IOException {
        final File report = folder.resolve("calls.jsonl").toFile();
        Files.write(report.toPath(), ("{\"kind\":\"process\",\"target\":\"process:docker\",\"outcome\":\"refused\","
                + "\"caller\":\"example.App.main(App.java:71)\"}\n").getBytes(StandardCharsets.UTF_8));
        final List<RefusedCall> calls = RefusedCall.in(report);
        assertThat(new StandIns(LocalStartSettings.parse("{}", folder.toFile())).decide(calls.get(0)).getStopReason())
                .contains("can't be stood in for").contains("spring.docker.compose.enabled=false");
    }
}
