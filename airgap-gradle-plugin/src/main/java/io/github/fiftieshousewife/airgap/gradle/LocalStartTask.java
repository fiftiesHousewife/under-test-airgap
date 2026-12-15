package io.github.fiftieshousewife.airgap.gradle;

import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.Callable;
import org.gradle.api.GradleException;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.plugins.JavaPlugin;
import org.gradle.api.tasks.JavaExec;

// Registers airgapLocalStart in each project: it makes the application, as the project's start task runs it (bootRun by
// default), start on its own, by the loop in localstart, with the settings in testing/airgap-local-start.json at the
// build's root. It runs whatever the start task depends on (its classes, and Spring Boot's task that works out its main
// class), without running the start task itself. In a Java project, characterizationTest follows it, so a run ends with
// the tests it wrote, run.
final class LocalStartTask {

    static final String NAME = "airgapLocalStart";

    private LocalStartTask() {
    }

    static void register(final Project project) {
        project.getTasks().register(NAME, task -> {
            task.setGroup("verification");
            task.setDescription("Makes the application start on its own, standing in for each system it reaches.");
            task.getOutputs().upToDateWhen(ignoredEach -> false);
            task.dependsOn((Callable<Object>) () -> startTask(project).getTaskDependencies());
            task.doFirst(WriteSkills.of(project));
            task.doLast(new RunLocalStart(project));
            notCached(task, "it reads the start task and resolves the server's libraries as it runs");
            if (writesTests(project)) {
                project.getPlugins().withType(JavaPlugin.class,
                        ignored -> task.finalizedBy(CharacterizationTests.TEST_TASK));
            }
        });
    }

    // A run that keeps the application running writes no tests, so it runs none, which would be the last run's
    static boolean writesTests(final Project project) {
        return !project.hasProperty(RunLocalStart.KEEP_RUNNING) && !project.hasProperty(RunLocalStart.CREATES_ONLY);
    }

    // Tells Gradle 7.4 and later the task can't be kept in the configuration cache, so a build that turns the cache on
    // runs it without storing the cache, where it would otherwise fail; an older Gradle has no such cache
    static void notCached(final Task task, final String why) {
        try {
            task.getClass().getMethod("notCompatibleWithConfigurationCache", String.class).invoke(task, why);
        } catch (NoSuchMethodException older) {
            // A Gradle before 7.4 has no configuration cache, so the task runs as it is
        } catch (IllegalAccessException | InvocationTargetException unexpected) {
            throw new GradleException("airgap: Gradle refused to mark " + task.getName() + " as not cached",
                    unexpected);
        }
    }

    // The start task the settings name.
    static JavaExec startTask(final Project project) throws IOException {
        return startTask(project, settings(project));
    }

    static JavaExec startTask(final Project project, final LocalStartSettings settings) {
        return (JavaExec) project.getTasks().getByName(settings.getTask());
    }

    static LocalStartSettings settings(final Project project) throws IOException {
        return LocalStartSettings.read(project.getRootDir());
    }

    // Whether the explorer ran with any password accepted, so the tests written from it run so too
    static boolean isAnyPassword(final Project project) throws IOException {
        return settings(project).isAnyPassword();
    }
}
