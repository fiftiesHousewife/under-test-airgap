package io.github.fiftieshousewife.airgap.localstart;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A program the start ran can't be stood in for: the loop says to turn off what starts it, not to add a system.
// Found by the JHipster sample's trial, whose Spring Boot started docker for its Docker Compose support.
class StandInsProgramTest {

    @Test
    void saysToTurnOffWhatStartsAProgram(@TempDir final Path folder) throws IOException {
        final RefusedCall program = StandInsTest.call(folder, "{\"kind\":\"process\",\"target\":\"process:docker\","
                + "\"outcome\":\"refused\",\"caller\":\"example.App.main(App.java:71)\"}");
        assertThat(new StandIns(LocalStartSettings.parse("{}", folder.toFile())).decide(program).getStopReason())
                .contains("can't be stood in for").contains("spring.docker.compose.enabled=false");
    }
}
