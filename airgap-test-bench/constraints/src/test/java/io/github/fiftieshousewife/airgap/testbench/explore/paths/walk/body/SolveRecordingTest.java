package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SolveRecordingTest {

    @TempDir
    Path folder;

    @Test
    @DisplayName("A solve given a file records to it, and one given none records nothing")
    void recordsToTheFileGiven() throws ReflectiveOperationException {
        final Path file = folder.resolve("solve.jfr");
        try (SolveRecording recording = SolveRecording.started(file.toString())) {
            assertThat(recording.isRecording()).isTrue();
        }
        try (SolveRecording none = SolveRecording.started(null)) {
            assertAll(
                    () -> assertThat(Files.size(file)).isPositive(),
                    () -> assertThat(none.describe()).isEmpty());
        }
    }
}
