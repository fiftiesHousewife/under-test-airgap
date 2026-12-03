package io.github.fiftieshousewife.airgap.shared;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;

/**
 * The names of the agent's report files in a build's output folder: a folder ({@link #FOLDER}) holding a folder for
 * each run, which holds the run's report ({@link #REPORT}, a JSON line a call) and its summary ({@link #SUMMARY});
 * the local-start loop's run is named {@link #LOCAL_START}, as is its folder.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The build tool's own output folder, only read")
public final class ReportFiles {

    public static final String FOLDER = "airgap";
    public static final String REPORT = "calls.jsonl";
    public static final String SUMMARY = "calls-summary.json";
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
