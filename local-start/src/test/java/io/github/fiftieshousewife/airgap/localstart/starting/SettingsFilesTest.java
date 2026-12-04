package io.github.fiftieshousewife.airgap.localstart.starting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsFilesTest {

    private static void write(final Path file, final String text) throws IOException {
        Files.createDirectories(file.toAbsolutePath().resolveSibling("."));
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
    }

    private static String read(final Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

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
