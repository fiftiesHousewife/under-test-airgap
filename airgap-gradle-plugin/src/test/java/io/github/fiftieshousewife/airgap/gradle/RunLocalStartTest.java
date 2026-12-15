package io.github.fiftieshousewife.airgap.gradle;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.fiftieshousewife.airgap.localstart.Outcome;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import org.gradle.api.GradleException;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// A loop that stops fails airgapLocalStart, so a build or CI sees it, even when the console drew its box as it went
class RunLocalStartTest {

    @TempDir
    Path folder;

    @Test
    void failsTheTaskWhenTheLoopStopsAfterDrawingItsBox() throws IOException {
        Files.createDirectories(folder.resolve("testing"));
        Files.write(folder.resolve("testing/airgap-local-start.json"), "{\"console\": \"steps\"}"
                .getBytes(StandardCharsets.UTF_8));
        final Project project = ProjectBuilder.builder().withProjectDir(folder.toFile()).build();
        final Task task = project.getTasks().register("airgapLocalStart").get();
        final Outcome stopped = new Outcome(false, "stopped: 1 call blocked", Collections.<String>emptyList(),
                Collections.emptyMap(), Collections.emptyList());

        assertThatThrownBy(() -> new RunLocalStart(project).report(task, stopped)).isInstanceOf(GradleException.class)
                .hasMessage("airgap: stopped: 1 call blocked");
    }
}
