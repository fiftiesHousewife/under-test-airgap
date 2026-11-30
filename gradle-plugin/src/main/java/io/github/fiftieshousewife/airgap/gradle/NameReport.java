package io.github.fiftieshousewife.airgap.gradle;

import java.io.File;
import org.gradle.api.Action;
import org.gradle.api.Task;
import org.gradle.api.file.RegularFile;
import org.gradle.api.provider.Provider;

// After a guarded task, names its report if the task made risky calls, so a build of many projects says which did.
final class NameReport implements Action<Task> {

    private final Provider<RegularFile> report;

    NameReport(final Provider<RegularFile> report) {
        this.report = report;
    }

    @Override
    public void execute(final Task task) {
        final File file = report.get().getAsFile();
        if (file.isFile()) {
            task.getLogger().lifecycle("airgap: {} made risky calls; see {}", task.getPath(), file);
        }
    }
}
