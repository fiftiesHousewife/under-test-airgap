package io.github.fiftieshousewife.airgap.agentapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A run reports in airgap/<run>/calls.jsonl under the build's output folder; the runs are the folders there, none when
// nothing ran; and a start that names no java gets this JVM's.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "This JVM's own java.home, only compared")
class ReportFilesTest {

    @Test
    void namesEachRunsReportAndFindsTheRuns(@TempDir final Path output) throws IOException {
        Files.createDirectories(output.resolve("airgap/test"));
        Files.createFile(output.resolve("airgap/not-a-run.txt"));
        assertAll(
                () -> assertThat(ReportFiles.reportOf(output.toFile(), "test"))
                        .isEqualTo(output.resolve("airgap/test/calls.jsonl").toFile()),
                () -> assertThat(ReportFiles.runsIn(output.resolve("airgap").toFile()))
                        .containsExactly(output.resolve("airgap/test").toFile()),
                () -> assertThat(ReportFiles.runsIn(output.resolve("none").toFile())).isEmpty(),
                () -> assertThat(new File(RunningJava.program())).hasName("java")
                        .hasParent(new File(System.getProperty("java.home"), "bin")));
    }
}
