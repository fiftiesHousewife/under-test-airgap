package io.github.fiftieshousewife.airgap.gradle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.gradle.api.GradleException;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.tasks.JavaExec;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// airgapLocalStart: takes its start task from the settings, puts the task's command together from its parts, is
// followed by characterizationTest, and refuses a start task that doesn't run with the agent.
class LocalStartTaskTest {

    @TempDir
    Path folder;

    // The agent's jar is a file here, as in the plugin's other tests, so nothing is downloaded.
    private Project project() throws IOException {
        final Project project = ProjectBuilder.builder().withProjectDir(folder.toFile()).build();
        project.getPluginManager().apply("java");
        project.getPluginManager().apply(AirgapPlugin.class);
        final Configuration agent = project.getConfigurations().getByName(AirgapPlugin.AGENT_CONFIGURATION);
        agent.getDependencies().clear();
        agent.getDependencies().add(project.getDependencies().create(project.files(
                Files.createFile(folder.resolve("airgap-agent.jar")).toFile())));
        return project;
    }

    private static JavaExec bootRun(final Project project) {
        final JavaExec run = project.getTasks().register("bootRun", JavaExec.class).get();
        run.getMainClass().set("example.Orders");
        run.setClasspath(project.files("classes"));
        run.args("--server.port=0");
        return run;
    }

    @Test
    void takesItsStartTaskFromTheSettingsAndItsCommandFromTheTasksParts() throws IOException {
        final Project project = project();
        Files.createDirectories(folder.resolve("testing"));
        Files.write(folder.resolve("testing/airgap-local-start.json"), "{\"task\": \"bootRun\", \"settle\": 3}"
                .getBytes(StandardCharsets.UTF_8));
        final JavaExec run = bootRun(project);
        final List<String> command = JavaProgram.commandOf(run);
        final Task task = project.getTasks().getByName(LocalStartTask.NAME);

        assertAll(
                () -> assertThat(LocalStartTask.startTask(project)).isSameAs(run),
                () -> assertThat(LocalStartTask.settings(project).getSettleSeconds()).isEqualTo(3),
                () -> assertThat(command.get(0)).endsWith("java"),
                () -> assertThat(command.get(command.indexOf("-cp") + 1)).endsWith("classes"),
                () -> assertThat(command).containsSubsequence("-cp", "example.Orders", "--server.port=0"),
                () -> assertThat(task.getGroup()).isEqualTo("verification"),
                () -> assertThat(task.getFinalizedBy().getDependencies(task)).extracting(Task::getName)
                        .containsExactly(CharacterizationTests.TEST_TASK));
    }

    @Test
    void runsNoTestsAfterARunThatKeepsTheApplicationRunning() throws IOException {
        final Project project = project();
        project.getExtensions().getExtraProperties().set(RunLocalStart.CREATES_ONLY, "");
        assertThat(LocalStartTask.writesTests(project)).isFalse();
    }

    @Test
    void refusesAStartTaskThatDoesntRunWithTheAgent() throws IOException {
        final Project project = project();
        project.getExtensions().getByType(AirgapExtension.class).getGuardJavaExec().set(false);
        bootRun(project);
        final Task task = project.getTasks().getByName(LocalStartTask.NAME);

        assertThatThrownBy(() -> task.getActions().forEach(action -> action.execute(task)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("doesn't run with the airgap agent");
    }

    @Test
    void namesSettingsThatArentRight() throws IOException {
        final Project project = project();
        Files.createDirectories(folder.resolve("testing"));
        Files.write(folder.resolve("testing/airgap-local-start.json"), "{\"task\": ".getBytes(StandardCharsets.UTF_8));
        final Task task = project.getTasks().getByName(LocalStartTask.NAME);

        assertThatThrownBy(() -> task.getActions().forEach(action -> action.execute(task)))
                .isInstanceOf(GradleException.class).hasMessageContaining("isn't right");
    }

    @Test
    void bothTasksTellGradleTheyCantBeKeptInTheConfigurationCache() throws IOException {
        final Project project = project();
        assertAll(
                () -> assertThat(notCachedBecause(project.getTasks().getByName(LocalStartTask.NAME)))
                        .hasValueSatisfying(why -> assertThat(why).contains("start task")),
                () -> assertThat(notCachedBecause(project.getTasks().getByName(CharacterizationTests.TEST_TASK)))
                        .hasValueSatisfying(why -> assertThat(why).contains("start task")));
    }

    // The tests follow the loop, but not one that failed, whose tests would be the last start's
    @Test
    void theTestsAreSkippedAfterALoopThatFailed() throws IOException, ReflectiveOperationException {
        final Project project = project();
        final Task start = project.getTasks().getByName(LocalStartTask.NAME);
        final Task tests = project.getTasks().getByName(CharacterizationTests.TEST_TASK);
        final boolean beforeAnyFailure = runs(tests);
        start.getState().getClass().getMethod("setOutcome", RuntimeException.class)
                .invoke(start.getState(), new GradleException("stopped"));
        final boolean afterAFailure = runs(tests);
        assertAll(
                () -> assertThat(beforeAnyFailure).isTrue(),
                () -> assertThat(afterAFailure).isFalse());
    }

    // Whether the task's onlyIf conditions let it run, as Gradle's own task interface holds them
    private static boolean runs(final Task task) throws ReflectiveOperationException {
        final Object onlyIf = task.getClass().getMethod("getOnlyIf").invoke(task);
        return (Boolean) onlyIf.getClass().getMethod("isSatisfiedBy", Object.class).invoke(onlyIf, task);
    }

    // Why Gradle won't keep the task in the configuration cache, as its own task interface holds it
    private static Optional<String> notCachedBecause(final Task task) throws ReflectiveOperationException {
        return ((Optional<?>) task.getClass().getMethod("getReasonTaskIsIncompatibleWithConfigurationCache")
                .invoke(task)).map(String::valueOf);
    }
}
