package io.github.fiftieshousewife.airgap.shared;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;

/**
 * The names of the agent's report files in a build's output folder: {@code airgap/<run>/calls.jsonl}, with its
 * summary and the run's baseline beside it, and the local-start loop's folder among the runs.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The build tool's own output folder, only read")
public final class ReportFiles {

    /** The folder in the build's output folder that holds a folder for each run. */
    public static final String FOLDER = "airgap";
    /** The report, a JSON line a call. */
    public static final String REPORT = "calls.jsonl";
    /** The report's summary. */
    public static final String SUMMARY = "calls-summary.json";
    /** The local-start loop's run, and its folder. */
    public static final String LOCAL_START = "local-start";

    private ReportFiles() {
    }

    /**
     * @param output the build's output folder ({@code build} or {@code target})
     * @param run the run's name
     * @return where the run's report is written
     */
    public static File reportOf(final File output, final String run) {
        return new File(new File(new File(output, FOLDER), run), REPORT);
    }

    /**
     * @param reports a build's report folder ({@code build/airgap})
     * @return the folder of each run in it; none if there is no such folder
     */
    public static File[] runsIn(final File reports) {
        final File[] runs = reports.listFiles(File::isDirectory);
        return runs == null ? new File[0] : runs;
    }
}
