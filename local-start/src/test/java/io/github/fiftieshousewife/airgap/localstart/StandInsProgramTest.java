package io.github.fiftieshousewife.airgap.localstart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A program the start ran, or a file it read or wrote outside the project, can't be stood in for: the loop says to
// turn off what starts the program, or how to allow the file, not to add a system. Found by the JHipster sample's
// trial, whose Spring Boot started docker for its Docker Compose support, and Openfire's, which read its own settings
// from a folder outside the build that started it.
class StandInsProgramTest {

    @Test
    void saysToTurnOffWhatStartsAProgram(@TempDir final Path folder) throws IOException {
        final RefusedCall program = StandInsTest.call(folder, "{\"kind\":\"process\",\"target\":\"process:docker\","
                + "\"outcome\":\"refused\",\"caller\":\"example.App.main(App.java:71)\"}");
        assertThat(new StandIns(LocalStartSettings.parse("{}", folder.toFile())).decide(program).getStopReason())
                .contains("can't be stood in for").contains("spring.docker.compose.enabled=false");
    }

    @Test
    void saysHowToAllowAFileOutsideTheProject(@TempDir final Path folder) throws IOException {
        final StandIns standIns = new StandIns(LocalStartSettings.parse("{}", folder.toFile()));
        final RefusedCall read = StandInsTest.call(folder, "{\"kind\":\"file-read\","
                + "\"target\":\"/opt/app/conf/app.xml\",\"outcome\":\"refused\","
                + "\"caller\":\"example.App.main(App.java:12)\"}");
        final RefusedCall write = StandInsTest.call(folder, "{\"kind\":\"file-write\","
                + "\"target\":\"/opt/app/logs/a.log\",\"outcome\":\"refused\","
                + "\"caller\":\"example.App.main(App.java:13)\"}");
        assertAll(
                () -> assertThat(standIns.decide(read).getStopReason()).contains("file:/opt/app/conf/app.xml")
                        .doesNotContain("add one and choose its stand-in"),
                () -> assertThat(standIns.decide(write).getStopReason()).contains("write_folders"));
    }
}
