package io.github.fiftieshousewife.airgap.gradle;

import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import java.io.IOException;
import java.util.concurrent.Callable;
import org.gradle.api.Project;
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
            task.getOutputs().upToDateWhen(each -> false);
            task.dependsOn((Callable<Object>) () -> startTask(project).getTaskDependencies());
            task.doFirst(WriteSkills.of(project));
            task.doLast(new RunLocalStart(project));
            project.getPlugins().withType(JavaPlugin.class, java -> task.finalizedBy(CharacterizationTests.TEST_TASK));
        });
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
