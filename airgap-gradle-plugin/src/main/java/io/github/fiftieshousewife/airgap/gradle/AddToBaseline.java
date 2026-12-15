package io.github.fiftieshousewife.airgap.gradle;

import io.github.fiftieshousewife.airgap.agentapi.BaselineFile;
import io.github.fiftieshousewife.airgap.agentapi.ReportFiles;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Set;
import java.util.TreeSet;
import org.gradle.api.Action;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.file.FileCollection;

// The action of the root project's airgapBaseline task (or, when the root doesn't apply the plugin, of each project's
// that does): adds every call the guarded tasks' last runs made, in every
// project, to the build's baseline, testing/airgap-baseline.json, starting it if there is none, and names each call it
// adds, for a person to look through before committing the file. A run stops at the first call it refuses, so a
// baseline is built over several rounds: each round lets the calls added before it go ahead, and the run gets
// further.
final class AddToBaseline implements Action<Task> {

    private final FileCollection reports;
    private final File baseline;

    // reports: each project's report folders' folder, build/airgap
    // baseline: the build's baseline
    AddToBaseline(final FileCollection reports, final File baseline) {
        this.reports = reports;
        this.baseline = baseline;
    }

    // Whether a project keeps the build's airgapBaseline task: the root project, or, when the plugin isn't applied to
    // the root, each project it is applied to, for its own projects' reports
    static boolean keptBy(final Project project) {
        final Project root = project.getRootProject();
        return project.equals(root) || root.getExtensions().findByType(AirgapExtension.class) == null;
    }

    // Returns the path of the airgapBaseline task a project's guarded tasks are followed by, with
    // -Pairgap.baseline=update
    static String pathFor(final Project project) {
        final Project keeper = keptBy(project) ? project : project.getRootProject();
        return (keeper.equals(project.getRootProject()) ? "" : keeper.getPath()) + ":" + AirgapPlugin.BASELINE_TASK;
    }

    @Override
    public void execute(final Task task) {
        try {
            final Set<String> known = BaselineFile.entries(baseline);
            final Set<String> added = newCalls(known);
            if (added.isEmpty()) {
                task.getLogger().lifecycle("airgap: the baseline {} lists every call the last runs made", baseline);
                return;
            }
            final Set<String> all = new TreeSet<>(known);
            all.addAll(added);
            BaselineFile.write(baseline, all);
            task.getLogger().lifecycle("airgap: added {} calls to the baseline {}; look through them before committing"
                    + " it, since the next run lets them go ahead:", added.size(), baseline);
            added.forEach(entry -> task.getLogger().lifecycle("  {}", entry));
        } catch (IOException unwritable) {
            throw new UncheckedIOException("airgap: can't update the baseline " + baseline, unwritable);
        }
    }

    // Every run's calls, in every project, that the baseline doesn't list.
    private Set<String> newCalls(final Set<String> known) throws IOException {
        final Set<String> added = new TreeSet<>();
        for (final File folder : reports.getFiles()) {
            for (final File run : ReportFiles.runsIn(folder)) {
                added.addAll(BaselineFile.newIn(run, known));
            }
        }
        return added;
    }
}
