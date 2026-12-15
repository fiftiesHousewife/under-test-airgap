package io.github.fiftieshousewife.airgap.maven;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agentapi.RunFiles;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// Each run of this build is logged with what it ran with; an earlier build's run is passed over.
class RunLinesTest {

    private static Path run(final Path output, final String name, final String written) throws IOException {
        final Path folder = Files.createDirectories(output.resolve("airgap").resolve(name));
        return Files.write(folder.resolve(RunFiles.FILE), written.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void logsTheRunsOfThisBuildAndSaysSoWhenAFileCantBeRead(@TempDir final Path output) throws IOException {
        final long written = run(output, "surefire-default-test", "{\"mode\":\"log\",\"allow\":[]}\n").toFile()
                .lastModified();
        run(output, "failsafe-default", "not json");
        assertAll(
                () -> assertThat(RunLines.of(output.toString(), written)).hasSize(2).anySatisfy(line ->
                        assertThat(line).isEqualTo("airgap: surefire-default-test ran in mode log; settings file:"
                                + " none; allowed: nothing")).anySatisfy(line ->
                        assertThat(line).startsWith("airgap: couldn't read ").contains("failsafe-default")),
                () -> assertThat(RunLines.of(output.toString(), written + 3_600_000)).isEmpty(),
                () -> assertThat(RunLines.of(output.resolve("no-output").toString(), 0)).isEmpty());
    }
}
