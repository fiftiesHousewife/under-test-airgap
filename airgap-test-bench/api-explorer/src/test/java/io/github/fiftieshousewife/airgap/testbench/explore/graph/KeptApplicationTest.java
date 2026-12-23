package io.github.fiftieshousewife.airgap.testbench.explore.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KeptApplicationTest {

    @Test
    @DisplayName("The application's own code is its class path's entries inside its project, and none with no project")
    void readsItsOwnCodeFromTheClassPathInsideItsProject(@TempDir final Path folder) {
        final File project = folder.resolve("project").toFile();
        final File own = new File(project, "build/classes");
        final File library = folder.resolve("lib/gson.jar").toFile();
        final KeptApplication.Running.RunningBuilder running = KeptApplication.Running.builder()
                .record(folder.resolve("calls-sql.jsonl").toFile())
                .document(folder.resolve("api-document.json").toFile())
                .start(Arrays.asList("java", "-cp", own.getPath() + File.pathSeparator + library.getPath(), "Main"));
        assertAll(
                () -> assertThat(KeptApplication.of(running.project(project).build()).folders())
                        .isEqualTo(own.getAbsolutePath()),
                () -> assertThat(KeptApplication.of(running.project(null).build()).folders()).isEmpty());
    }
}
