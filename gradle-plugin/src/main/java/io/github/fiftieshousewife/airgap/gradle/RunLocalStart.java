package io.github.fiftieshousewife.airgap.gradle;

import io.github.fiftieshousewife.airgap.localstart.LocalStartSettings;
import io.github.fiftieshousewife.airgap.localstart.LoopRun;
import io.github.fiftieshousewife.airgap.localstart.Outcome;
import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.gradle.api.Action;
import org.gradle.api.GradleException;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.tasks.JavaExec;

// The action of airgapLocalStart: starts the application as its start task would, with the agent refusing, the local
// profile written under build/airgap/local-start, and the settings' arguments, until it starts on its own or the loop
// stops for a person, which fails the task with why.
final class RunLocalStart implements Action<Task> {

    private final Project project;

    RunLocalStart(final Project project) {
        this.project = project;
    }

    @Override
    public void execute(final Task task) {
        try {
            report(task, loop());
        } catch (IOException failed) {
            throw new GradleException("airgap: the local-start loop couldn't run: " + failed.getMessage(), failed);
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
            throw new GradleException("airgap: the local-start loop was stopped", stopped);
        }
    }

    private Outcome loop() throws IOException, InterruptedException {
        final LocalStartSettings settings = LocalStartTask.settings(project);
        final JavaExec start = LocalStartTask.startTask(project);
        final File folder = project.getLayout().getBuildDirectory().dir("airgap/local-start").get().getAsFile();
        final Map<String, String> environment = new LinkedHashMap<>();
        start.getEnvironment().forEach((name, value) -> environment.put(name, String.valueOf(value)));
        return LoopRun.builder().settings(settings).root(project.getRootDir()).folder(folder)
                .command(StartCommand.of(JavaProgram.commandOf(start), settings.getArguments(), folder))
                .directory(start.getWorkingDir()).environment(environment).libraries(new GradleLibraries(project))
                .report(project.getLayout().getBuildDirectory().file("airgap/" + start.getName() + "/calls.jsonl")
                        .get().getAsFile())
                .build().run();
    }

    private static void report(final Task task, final Outcome outcome) {
        outcome.getStarts().forEach(line -> task.getLogger().lifecycle("airgap: {}", line));
        outcome.getStandIns().forEach((name, standIn) -> task.getLogger().lifecycle("airgap: stand-in {}={} ({})",
                name, standIn.shownAs(name), standIn.getWhy()));
        if (!outcome.isFinished()) {
            throw new GradleException("airgap: " + outcome.getMessage());
        }
        task.getLogger().lifecycle("airgap: {}", outcome.getMessage());
    }
}
