package io.github.fiftieshousewife.airgap.gradle;

import io.github.fiftieshousewife.airgap.agentapi.BaselineFile;
import io.github.fiftieshousewife.airgap.agentapi.ReportFiles;
import io.github.fiftieshousewife.airgap.agentapi.RunFiles;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.gradle.api.Action;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.file.Directory;
import org.gradle.api.file.RegularFile;
import org.gradle.api.provider.Provider;

// The action of each project's airgapReports task, which runs after every guarded task in the project, even one whose
// tests failed: names each report that has calls in it, and, where the build has a baseline (testing/
// airgap-baseline.json at its root), the calls the baseline doesn't list, which a run in refuse mode refused. Only
// the tasks that ran in this build are named: each leaves a marker in its report's folder when it starts, which this
// removes.
final class AnnounceReports implements Action<Task> {

    static final String RAN = ".ran";

    private final Provider<Directory> reports;
    private final File baseline;

    // reports: the project's report folders' folder, build/airgap
    // baseline: the build's baseline, which may not be there
    AnnounceReports(final Provider<Directory> reports, final File baseline) {
        this.reports = reports;
        this.baseline = baseline;
    }

    // A project's report folders' folder, build/airgap.
    static Provider<Directory> folderOf(final Project project) {
        return project.getLayout().getBuildDirectory().dir(ReportFiles.FOLDER);
    }

    // The report of one of a project's guarded tasks, build/airgap/<task>/calls.jsonl.
    static Provider<RegularFile> reportOf(final Project project, final String task) {
        return project.getLayout().getBuildDirectory().file(ReportFiles.FOLDER + "/" + task + "/" + ReportFiles.REPORT);
    }

    @Override
    public void execute(final Task task) {
        try {
            for (final File run : runsThatRan()) {
                announce(task, run);
            }
        } catch (IOException unreadable) {
            throw new UncheckedIOException("airgap: can't read a report's baseline", unreadable);
        }
    }

    // The report folders of the tasks that ran in this build, whose markers are removed.
    private List<File> runsThatRan() throws IOException {
        final List<File> ran = new ArrayList<>();
        for (final File run : ReportFiles.runsIn(reports.get().getAsFile())) {
            if (Files.deleteIfExists(new File(run, RAN).toPath())) {
                ran.add(run);
            }
        }
        return ran;
    }

    private void announce(final Task task, final File run) throws IOException {
        final String ranWith = RunFiles.lineFor(run);
        if (ranWith != null) {
            task.getLogger().lifecycle("{}", ranWith);
        }
        final File report = new File(run, ReportFiles.REPORT);
        if (!report.isFile()) {
            return;
        }
        task.getLogger().lifecycle("airgap: {} made risky calls; see {}", run.getName(), report);
        if (baseline.isFile()) {
            final Set<String> added = BaselineFile.newIn(run, BaselineFile.entries(baseline));
            if (!added.isEmpty()) {
                task.getLogger().lifecycle("airgap: {} of its calls aren't in the baseline {}, so they were refused or"
                        + " only reported; with -Pairgap.baseline=update the run adds them to it:", added.size(),
                        baseline);
                added.forEach(entry -> task.getLogger().lifecycle("  {}", entry));
            }
        }
    }
}
