package io.github.fiftieshousewife.airgap.gradle;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import org.gradle.api.Action;
import org.gradle.api.Task;
import org.gradle.api.file.RegularFile;
import org.gradle.api.provider.Provider;

// Deletes a task's report before the task runs, so the report holds that run's calls only, and leaves a marker that
// the task ran, for AnnounceReports to name its report.
final class ClearReport implements Action<Task> {

    private final Provider<RegularFile> report;

    ClearReport(final Provider<RegularFile> report) {
        this.report = report;
    }

    @Override
    public void execute(final Task task) {
        try {
            final Path file = report.get().getAsFile().toPath();
            Files.deleteIfExists(file);
            Files.createDirectories(Objects.requireNonNull(file.getParent(), "the report's folder"));
            Files.write(file.resolveSibling(AnnounceReports.RAN), new byte[0]);
        } catch (IOException e) {
            throw new UncheckedIOException("airgap: can't delete the old report " + report.get(), e);
        }
    }
}
