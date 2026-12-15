package io.github.fiftieshousewife.airgap.gradle;

import io.github.fiftieshousewife.airgap.agentapi.BaselineFile;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.TreeSet;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.tasks.testing.Test;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.io.TempDir;

// After each guarded task, the project names the reports of the tasks that ran and the calls the baseline doesn't
// list; the root project's airgapBaseline adds every run's calls to the baseline, and runs after each guarded task
// with -Pairgap.baseline=update.
class BaselineTasksTest {

    private static final String KNOWN = "{\"kind\":\"tcp\",\"target\":\"db.example.invalid:5432\"}";
    private static final String NEW = "{\"kind\":\"host-lookup\",\"target\":\"new.example.invalid\"}";

    @TempDir
    Path folder;

    private Project project(final boolean update) {
        final Project project = ProjectBuilder.builder().withProjectDir(folder.toFile()).build();
        if (update) {
            project.getExtensions().getExtraProperties().set("airgap.baseline", "update");
        }
        project.getPluginManager().apply("java");
        project.getPluginManager().apply(AirgapPlugin.class);
        return project;
    }

    private static void write(final File file, final String text) throws IOException {
        Files.createDirectories(file.getParentFile().toPath());
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    private static void runActions(final Task task) {
        task.getActions().forEach(action -> action.execute(task));
    }

    private File run(final Project project, final String task) {
        return project.getLayout().getBuildDirectory().dir("airgap/" + task).get().getAsFile();
    }

    @org.junit.jupiter.api.Test
    void eachGuardedTaskIsFollowedByItsReportsAndWithUpdateByTheBaseline() {
        final Test plain = (Test) project(false).getTasks().getByName("test");
        final Project updating = ProjectBuilder.builder().withProjectDir(folder.resolve("u").toFile()).build();
        updating.getExtensions().getExtraProperties().set("airgap.baseline", "update");
        updating.getPluginManager().apply("java");
        updating.getPluginManager().apply(AirgapPlugin.class);
        final Test test = (Test) updating.getTasks().getByName("test");

        assertAll(
                () -> assertThat(plain.getFinalizedBy().getDependencies(plain)).extracting(Task::getName)
                        .containsExactly(AirgapPlugin.REPORTS_TASK),
                () -> assertThat(test.getFinalizedBy().getDependencies(test)).extracting(Task::getName)
                        .containsExactlyInAnyOrder(AirgapPlugin.REPORTS_TASK, AirgapPlugin.BASELINE_TASK));
    }

    @org.junit.jupiter.api.Test
    void namesOnlyTheTasksThatRanAndClearsTheirMarkers() throws IOException {
        final Project project = project(false);
        final File ran = run(project, "test");
        final File earlier = run(project, "integrationTest");
        write(new File(ran, AnnounceReports.RAN), "");
        write(new File(ran, "calls.jsonl"), "{}\n");
        write(new File(ran, BaselineFile.WRITTEN_BY_A_RUN), "{\"baseline\":[\n" + NEW + "\n]}\n");
        write(new File(earlier, "calls.jsonl"), "{}\n");
        write(new File(folder.toFile(), BaselineFile.COMMITTED), "{\"baseline\":[\n" + KNOWN + "\n]}\n");

        runActions(project.getTasks().getByName(AirgapPlugin.REPORTS_TASK));

        assertAll(
                () -> assertThat(new File(ran, AnnounceReports.RAN)).doesNotExist(),
                () -> assertThat(BaselineFile.newIn(ran, Collections.singleton(KNOWN))).containsExactly(NEW));
    }

    @org.junit.jupiter.api.Test
    void addsEveryRunsCallsToTheBaselineKeepingWhatItHad() throws IOException {
        final Project project = project(false);
        final File baseline = new File(folder.toFile(), BaselineFile.COMMITTED);
        write(baseline, "{\"baseline\":[\n" + KNOWN + "\n]}\n");
        write(new File(run(project, "test"), BaselineFile.WRITTEN_BY_A_RUN),
                "{\"baseline\":[\n" + KNOWN + ",\n" + NEW + "\n]}\n");
        final Task update = project.getTasks().getByName(AirgapPlugin.BASELINE_TASK);

        runActions(update);
        final String once = new String(Files.readAllBytes(baseline.toPath()), StandardCharsets.UTF_8);
        runActions(update);

        assertAll(
                () -> assertThat(BaselineFile.entries(baseline)).isEqualTo(new TreeSet<>(Arrays.asList(KNOWN, NEW))),
                () -> assertThat(once).isEqualTo("{\"baseline\":[\n" + NEW + ",\n" + KNOWN + "\n]}\n"),
                () -> assertThat(new String(Files.readAllBytes(baseline.toPath()), StandardCharsets.UTF_8))
                        .as("nothing new the second time").isEqualTo(once));
    }

    @org.junit.jupiter.api.Test
    void startsABaselineWhereThereIsNone() throws IOException {
        final Project project = project(false);
        write(new File(run(project, "test"), BaselineFile.WRITTEN_BY_A_RUN), "{\"baseline\":[\n" + NEW + "\n]}\n");

        runActions(project.getTasks().getByName(AirgapPlugin.BASELINE_TASK));

        assertThat(BaselineFile.entries(new File(folder.toFile(), BaselineFile.COMMITTED))).containsExactly(NEW);
    }
}
