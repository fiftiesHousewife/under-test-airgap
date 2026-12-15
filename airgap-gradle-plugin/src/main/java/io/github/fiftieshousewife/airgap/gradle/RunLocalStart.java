package io.github.fiftieshousewife.airgap.gradle;

import io.github.fiftieshousewife.airgap.localstart.LoopFailure;
import io.github.fiftieshousewife.airgap.localstart.LoopRun;
import io.github.fiftieshousewife.airgap.localstart.Outcome;
import io.github.fiftieshousewife.airgap.localstart.console.KeptLines;
import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.console.Steps;
import io.github.fiftieshousewife.airgap.localstart.settings.LocalStartSettings;
import io.github.fiftieshousewife.airgap.localstart.starting.WhenReady;
import io.github.fiftieshousewife.airgap.shared.ModuleOpenings;
import io.github.fiftieshousewife.airgap.shared.ReportFiles;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.gradle.api.Action;
import org.gradle.api.GradleException;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.tasks.JavaExec;

// The action of airgapLocalStart: starts the application as its start task would, with the agent refusing, the local
// profile written under build/airgap/local-start, and the settings' arguments, until it starts on its own or the loop
// stops for a person, which fails the task with why. With -Pairgap.keepRunning, the ready application is kept
// running for requests until build/airgap/local-start/running.json is deleted. With -Pairgap.createsOnly, the explorer
// runs only the API document's creates, writing how each ended, and the application is then kept running so.
final class RunLocalStart implements Action<Task> {

    static final String KEEP_RUNNING = "airgap.keepRunning";
    static final String CREATES_ONLY = "airgap.createsOnly";
    private final Project project;

    RunLocalStart(final Project project) {
        this.project = project;
    }

    @Override
    public void execute(final Task task) {
        try {
            report(task, loop(task));
        } catch (IOException failed) {
            throw new GradleException("airgap: the local-start loop couldn't run: " + failed.getMessage(), failed);
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
            throw new GradleException("airgap: the local-start loop was stopped", stopped);
        }
    }

    private Outcome loop(final Task task) throws IOException, InterruptedException {
        final LocalStartSettings settings = LocalStartTask.settings(project);
        final JavaExec start = LocalStartTask.startTask(project, settings);
        final File report = ReportFiles.reportOf(project.getLayout().getBuildDirectory().get().getAsFile(),
                ReportFiles.LOCAL_START);
        final File folder = report.getParentFile();
        final Map<String, String> environment = new LinkedHashMap<>();
        start.getEnvironment().forEach((name, value) -> environment.put(name, String.valueOf(value)));
        return LoopFailure.kept(folder, () -> LoopRun.builder().settings(settings).root(project.getRootDir())
                .folder(folder).command(StartCommand.of(ModuleOpenings.added(JavaProgram.commandOf(start), openings()),
                        settings.getArguments(), folder))
                .directory(start.getWorkingDir()).environment(environment).libraries(new GradleLibraries(project))
                .report(report).progress(settings.isShownAsItGoes() ? shown(task, folder) : Progress.NONE)
                .whenReady(WhenReady.of(project.hasProperty(KEEP_RUNNING), project.hasProperty(CREATES_ONLY)))
                .build().run());
    }

    // The options opening the JDK's modules that the build gives Gradle's own JVM, in org.gradle.jvmargs, which the
    // application may need as much (see ModuleOpenings)
    private List<String> openings() throws IOException {
        final File file = new File(project.getRootDir(), "gradle.properties");
        final Properties properties = new Properties();
        if (file.isFile()) {
            try (InputStream in = Files.newInputStream(file.toPath())) {
                properties.load(in);
            }
        }
        return ModuleOpenings.declared(properties.getProperty("org.gradle.jvmargs"));
    }

    // The loop's lines at the quiet level, so ./gradlew -q shows them and nothing else, kept in console.txt, and what
    // it is doing now in Gradle's status area
    private Progress shown(final Task task, final File folder) throws IOException {
        return new StatusArea(new Steps(new KeptLines(folder, line -> task.getLogger().quiet("{}", line))), project);
    }

    // The loop's lines and how it ended, unless the console drew them as the loop went, ending in its box; a stop
    // fails the task either way, so a build or CI sees it
    void report(final Task task, final Outcome outcome) throws IOException {
        final boolean drawn = LocalStartTask.settings(project).isShownAsItGoes();
        if (!drawn) {
            outcome.lines().forEach(line -> task.getLogger().lifecycle("airgap: {}", line));
        }
        if (!outcome.isFinished()) {
            throw new GradleException("airgap: " + outcome.getMessage());
        }
        if (!drawn) {
            task.getLogger().lifecycle("airgap: {}", outcome.getMessage());
        }
    }
}
