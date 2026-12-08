package io.github.fiftieshousewife.airgap.gradle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.File;
import java.nio.file.Path;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.tasks.JavaExec;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// airgap's tests are compiled and run after each task the project's own test task depends on, such as one that
// writes into the main resources; and run on the class path of the task the application starts with, after their own
class AsTheProjectsTestsTest {

    @TempDir
    Path folder;

    @Test
    void runsOnTheClassPathOfTheTaskTheApplicationStartsWithAfterItsOwn() {
        final Project project = withThePlugin();
        project.getTasks().register("bootRun", JavaExec.class,
                start -> start.setClasspath(project.files("libs/server.jar")));
        assertThat(AsTheProjectsTests.startedOn(project).getFiles()).extracting(File::getName)
                .containsExactly("server.jar");
    }

    @Test
    void compilesAndRunsAfterWhatTheProjectsOwnTestsWaitFor() {
        final Project project = withThePlugin();
        project.getTasks().getByName("test").dependsOn(project.getTasks().register("resolve"));
        final Task compile = project.getTasks().getByName(project.getExtensions().getByType(SourceSetContainer.class)
                .getByName(CharacterizationTests.SOURCE_SET).getCompileJavaTaskName());
        final Task test = project.getTasks().getByName(CharacterizationTests.TEST_TASK);
        assertAll(
                () -> assertThat(compile.getTaskDependencies().getDependencies(compile)).extracting(Task::getName)
                        .contains("resolve"),
                () -> assertThat(test.getTaskDependencies().getDependencies(test)).extracting(Task::getName)
                        .contains("resolve"));
    }

    private Project withThePlugin() {
        final Project project = ProjectBuilder.builder().withProjectDir(folder.toFile()).build();
        project.getPluginManager().apply("java");
        project.getPluginManager().apply(AirgapPlugin.class);
        return project;
    }
}
