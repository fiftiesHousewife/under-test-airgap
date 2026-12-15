package io.github.fiftieshousewife.airgap.agentapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A run's line names its mode, its settings file and everything it allowed, from the file the agent left.
class RunFilesTest {

    private static File run(final Path output, final String name, final String written) throws IOException {
        final Path folder = Files.createDirectories(output.resolve(name));
        Files.write(folder.resolve(RunFiles.FILE), written.getBytes(StandardCharsets.UTF_8));
        return folder.toFile();
    }

    @Test
    void aRunsLineNamesItsModeItsSettingsFileAndWhatItAllowed(@TempDir final Path output) throws IOException {
        final File allowing = run(output, "test", "{\"mode\":\"report\",\"kind\":\"test\",\"settings_file\":"
                + "\"/work/testing/airgap.yaml\",\"allow\":[\"localhost:8089\",\"process:git\"]}\n");
        final File plain = run(output, "bootRun", "{\"mode\":\"refuse\",\"kind\":\"application\",\"allow\":[]}\n");
        assertAll(
                () -> assertThat(RunFiles.lineFor(allowing)).isEqualTo("airgap: test ran in mode report; settings"
                        + " file: /work/testing/airgap.yaml; allowed: localhost:8089, process:git"),
                () -> assertThat(RunFiles.lineFor(plain))
                        .isEqualTo("airgap: bootRun ran in mode refuse; settings file: none; allowed: nothing"),
                () -> assertThat(RunFiles.lineFor(output.resolve("no-such-run").toFile())).isNull());
    }
}
