package io.github.fiftieshousewife.airgap.maven;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.shared.ReportFiles;
import io.github.fiftieshousewife.airgap.shared.RunFiles;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

// What to log for each of a module's runs in this build: the mode it ran in, its settings file and what it allowed,
// as the agent wrote them in the run's folder. A file older than the build is an earlier build's, and is passed over.
final class RunLines {

    private RunLines() {
    }

    // output: the module's output folder; buildStarted: when this build started, in milliseconds
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "The folder comes from Maven's own model of the build, only read")
    static List<String> of(final String output, final long buildStarted) {
        final List<String> lines = new ArrayList<>();
        for (final File run : ReportFiles.runsIn(new File(output, ReportFiles.FOLDER))) {
            if (new File(run, RunFiles.FILE).lastModified() >= buildStarted) {
                lines.add(lineFor(run));
            }
        }
        return lines;
    }

    private static String lineFor(final File run) {
        try {
            return RunFiles.lineFor(run);
        } catch (IOException | IllegalArgumentException unreadable) {
            return "airgap: couldn't read " + new File(run, RunFiles.FILE) + ": " + unreadable.getMessage();
        }
    }
}
