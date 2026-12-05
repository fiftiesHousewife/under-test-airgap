package io.github.fiftieshousewife.airgap.localstart.starting;

import static io.github.fiftieshousewife.airgap.localstart.files.TestFiles.read;
import static io.github.fiftieshousewife.airgap.localstart.files.TestFiles.write;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsFilesTest {

    @Test
    void putsBackASettingALaunchSavedButLeavesBuildOutputAndOtherFiles(@TempDir final Path project)
            throws IOException, InterruptedException {
        write(project.resolve("conf/app.xml"), "<locale>en</locale>");
        write(project.resolve("build/made.xml"), "<made>1</made>");
        write(project.resolve("logs/app.log"), "launch 1");
        final Exerciser beforeEachLaunch = SettingsFiles.putBackBefore(() -> { }, project.toFile());
        beforeEachLaunch.run();
        write(project.resolve("conf/app.xml"), "<locale>cs</locale>");
        write(project.resolve("build/made.xml"), "<made>2</made>");
        write(project.resolve("logs/app.log"), "launch 2");
        beforeEachLaunch.run();
        assertAll(
                () -> assertThat(read(project.resolve("conf/app.xml"))).isEqualTo("<locale>en</locale>"),
                () -> assertThat(read(project.resolve("build/made.xml"))).isEqualTo("<made>2</made>"),
                () -> assertThat(read(project.resolve("logs/app.log"))).isEqualTo("launch 2"));
    }
}
