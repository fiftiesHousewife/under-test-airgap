package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.servers.RecordedResponses;
import io.github.fiftieshousewife.airgap.localstart.starting.Round;
import io.github.fiftieshousewife.airgap.localstart.starting.StartResult;
import java.io.File;
import java.io.IOException;
import java.util.List;
import lombok.Builder;

// How a start with nothing new refused ends: a round that builds something new (a schema, a stand-in server's answers)
// has the loop start again; else the loop has finished, if the start was ready, or stopped, if not, saying what may be
// why: the calls kept refused, the statements a stand-in database refused or failed to run, the explorer's requests
// answered with a server error, and the requests a stand-in server had no recorded answer for.
@Builder
final class Endings {

    static final String DETAILS = "what-went-wrong.txt";

    private final List<Round> rounds;
    private final StandIns standIns;
    private final File report;
    private final KeptRefused kept;
    private final Progress progress;

    // What the first round to build something new says it built, to start again; null if none did
    String rebuilt(final StartResult result) throws IOException, InterruptedException {
        progress.now("building what the next launch needs");
        for (final Round round : rounds) {
            final List<String> built = round.build(result);
            if (!built.isEmpty()) {
                progress.row("[+] " + round.saying() + LocalStart.lines(built));
                return round.saying() + LocalStart.lines(built);
            }
        }
        return null;
    }

    // Why the loop ended after the start: finished if it was ready, stopped if not, with what may be why
    String message(final StartResult result) throws IOException {
        return result.isReady() ? "finished: ready, and stayed so, with no call blocked" + unanswered()
                : "stopped: the start failed with no refused call:" + LocalStart.lines(result.getLastOutput())
                        + unanswered();
    }

    private String unanswered() throws IOException {
        final List<String> requests = standIns.unanswered();
        return kept.saying() + inFile(FailedStatements.in(report) + ServerErrors.in(report)) + (requests.isEmpty()
                ? "" : "\n  A stand-in server responded to these with an empty JSON object; record the response each"
                + " should get in " + RecordedResponses.FOLDER + ", in a file named for its system:"
                + LocalStart.lines(requests));
    }

    // A file's path from the project's folder, the one holding its build or target folder, so the line stays short
    static String fromTheProject(final File file) {
        for (File folder = file.getParentFile(); folder != null; folder = folder.getParentFile()) {
            if (("build".equals(folder.getName()) || "target".equals(folder.getName()))
                    && folder.getParentFile() != null) {
                return folder.getParentFile().toPath().relativize(file.toPath()).toString();
            }
        }
        return file.getPath();
    }

    // The details, written to a file beside the report, and a line naming it; nothing if there are none, so the
    // console's last lines stay short however many statements or requests went wrong
    private String inFile(final String details) throws IOException {
        if (details.isEmpty()) {
            return "";
        }
        final File file = new File(report.getAbsoluteFile().getParentFile(), DETAILS);
        TextFiles.write(file, details.trim() + System.lineSeparator());
        return "\n  The SQL statements H2 rejected or failed to run, and the HTTP requests that got a server error,"
                + " are in " + fromTheProject(file);
    }
}
