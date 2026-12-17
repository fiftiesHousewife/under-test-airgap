package io.github.fiftieshousewife.airgap.testbench.explore.replay;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KeptFilesTest {

    @Test
    @DisplayName("A file the run wrote over is put back and the run's copy moved aside; one it made is moved aside")
    void putsBackWhatTheRunWroteOver(@TempDir final Path loop) throws IOException {
        final Path live = Files.createDirectories(loop.resolve("live"));
        Files.writeString(loop.resolve("results"), "drive");
        final KeptFiles kept = KeptFiles.of(loop.toFile(), Arrays.asList("results", "login"), live.toFile());
        Files.writeString(loop.resolve("results"), "live");
        Files.writeString(loop.resolve("login"), "live");

        kept.putBack(live.toFile());

        assertAll(
                () -> assertThat(loop.resolve("results")).hasContent("drive"),
                () -> assertThat(loop.resolve("login")).doesNotExist(),
                () -> assertThat(live.resolve("results")).hasContent("live"),
                () -> assertThat(live.resolve("login")).hasContent("live"),
                () -> assertThat(live.resolve(KeptFiles.COPIES)).doesNotExist());
    }

    @Test
    @DisplayName("A run doesn't start while an earlier run's copies of the drive's files wait to be put back")
    void refusesToKeepFilesOverAnEarlierRunsCopies(@TempDir final Path loop) throws IOException {
        final Path live = Files.createDirectories(loop.resolve("live").resolve(KeptFiles.COPIES)).getParent();
        assertThatThrownBy(() -> KeptFiles.of(loop.toFile(), Arrays.asList("results"), live.toFile()))
                .isInstanceOf(IOException.class);
    }
}
