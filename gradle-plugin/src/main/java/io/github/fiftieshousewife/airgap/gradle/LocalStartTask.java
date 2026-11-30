package io.github.fiftieshousewife.airgap.gradle;

import io.github.fiftieshousewife.airgap.gradle.localstart.LocalStartSettings;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.Callable;
import org.gradle.api.Project;
import org.gradle.api.tasks.JavaExec;

// Registers airgapLocalStart in each project: it makes the application, as the project's start task runs it (bootRun
// by default), start on its own, by the loop in localstart, with the settings in testing/airgap-local-start.json at the
// build's root. It builds what the start task needs, without running the start task itself.
final class LocalStartTask {

    static final String NAME = "airgapLocalStart";

    private LocalStartTask() {
    }

    static void register(final Project project) {
        project.getTasks().register(NAME, task -> {
            task.setGroup("verification");
            task.setDescription("Makes the application start on its own, standing in for each system it reaches.");
            task.getOutputs().upToDateWhen(each -> false);
            task.dependsOn((Callable<Object>) () -> startTask(project).getClasspath());
            task.doLast(new RunLocalStart(project));
        });
    }

    // The start task the settings name.
    static JavaExec startTask(final Project project) throws IOException {
        final String name = settings(project).getTask();
        return (JavaExec) project.getTasks().getByName(name);
    }

    static LocalStartSettings settings(final Project project) throws IOException {
        final File file = new File(project.getRootDir(), LocalStartSettings.FILE);
        final String text = file.isFile()
                ? new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8) : "{}";
        try {
            return LocalStartSettings.parse(text, project.getRootDir());
        } catch (IllegalArgumentException wrong) {
            throw new UncheckedIOException(new IOException("airgap: " + file + " isn't right: " + wrong.getMessage(),
                    wrong));
        }
    }
}
