package io.github.fiftieshousewife.airgap.localstart;

import io.github.fiftieshousewife.airgap.localstart.choosing.CallToUnknownSystem;
import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import io.github.fiftieshousewife.airgap.localstart.files.WrittenBefore;
import io.github.fiftieshousewife.airgap.localstart.openapi.ApiDocument;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.HbmMappings;
import io.github.fiftieshousewife.airgap.localstart.schemas.sources.SchemaSources;
import io.github.fiftieshousewife.airgap.localstart.web.ServedPages;
import java.io.File;
import java.io.IOException;
import java.util.List;

// Each attempt after the first is set up afresh, so a chosen system gets its redirects, servers and H2 as a listed one.
final class Attempts {

    private static final int MOST_AGAIN = 5;

    interface Attempt {
        Outcome attempt() throws IOException, InterruptedException;

        // Null when nothing was chosen
        Attempt withChosenFor(List<CallToUnknownSystem> calls) throws IOException;
    }

    private Attempts() {
    }

    // The files on the application's class path read before each attempt: those that say how its schema is made, its
    // Hibernate mappings, its pages, and its API document
    static boolean isRead(final String name) {
        return SchemaSources.wants(name) || HbmMappings.wants(name) || ServedPages.reads(name)
                || ApiDocument.wants(name);
    }

    static Outcome untilNothingMoreChosen(final Attempt first) throws IOException, InterruptedException {
        Attempt run = first;
        Outcome outcome = run.attempt();
        for (int again = 0; again < MOST_AGAIN && isWorthChoosingFor(outcome); again++) {
            final Attempt chosen = run.withChosenFor(outcome.getUnknownSystemCalls());
            if (chosen == null) {
                return outcome;
            }
            run = chosen;
            outcome = run.attempt();
        }
        return outcome;
    }

    private static boolean isWorthChoosingFor(final Outcome outcome) {
        return !outcome.isFinished() && !outcome.getUnknownSystemCalls().isEmpty();
    }

    // Before an attempt's starts: the report is where it must be, and the loop says what earlier starts left
    static void before(final File folder, final File report, final Progress progress) throws IOException {
        requireReportInFolder(folder, report);
        WrittenBefore.tell(report, progress);
    }

    // The agent runs a schema only from under testing/ or the report's own folder.
    private static void requireReportInFolder(final File folder, final File report) {
        if (!folder.getAbsoluteFile().equals(report.getAbsoluteFile().getParentFile())) {
            throw new IllegalArgumentException("airgap: the start's report must be in the loop's folder, " + folder
                    + ", where the loop writes the schemas the agent may run: " + report);
        }
    }
}
