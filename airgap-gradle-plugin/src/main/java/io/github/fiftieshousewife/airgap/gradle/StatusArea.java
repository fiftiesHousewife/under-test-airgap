package io.github.fiftieshousewife.airgap.gradle;

import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import java.util.List;
import org.gradle.api.Project;
import org.gradle.api.internal.project.ProjectInternal;
import org.gradle.internal.logging.progress.ProgressLogger;
import org.gradle.internal.logging.progress.ProgressLoggerFactory;

// The loop's progress, with what it is doing now in Gradle's status area at the foot of the console, updated in place
// and never kept in the log. The status area is Gradle's own, reached through its progress loggers, which are
// internal to Gradle but the same from Gradle 5 to 9; the lines go to the progress it wraps.
final class StatusArea implements Progress {

    private final Progress lines;
    private final ProgressLogger status;
    private int start;

    StatusArea(final Progress lines, final Project project) {
        this.lines = lines;
        this.status = ((ProjectInternal) project).getServices().get(ProgressLoggerFactory.class)
                .newOperation(StatusArea.class);
        status.start("airgap local start", "reading the settings");
    }

    @Override
    public void began(final int number) {
        start = number;
        lines.began(number);
        now("starting the application and waiting for its log to say it is ready");
    }

    @Override
    public void now(final String text) {
        status.progress("launch " + start + ": " + text);
    }

    @Override
    public void row(final String text) {
        lines.row(text);
    }

    @Override
    public void bar(final String label, final double share, final String text) {
        lines.bar(label, share, text);
    }

    @Override
    public void ended(final String title, final List<String> rows) {
        status.completed();
        lines.ended(title, rows);
    }
}
