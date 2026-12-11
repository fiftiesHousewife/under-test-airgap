package io.github.fiftieshousewife.airgap.dialects.data;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The data folder and its logs as a run starts: an earlier run's removed, so the stand-in keeps nothing until the
 * explorer makes the folder afresh, and every version it keeps is in a file of this run's.
 */
public final class DataFolder {

    private static final Pattern STATE_PARTS = Pattern.compile("[/@]");
    private static final String LOG_ENDING = ".jsonl";

    private DataFolder() {
    }

    /**
     * @param log the data's log, {@code <report>-data.jsonl}
     * @return the folder beside it, {@code <report>-data}
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Beside the agent's report, from its settings")
    public static File beside(final File log) {
        final String path = log.getPath();
        return new File(path.endsWith(LOG_ENDING) ? path.substring(0, path.length() - LOG_ENDING.length())
                : path + "-folder");
    }

    /**
     * @param log the data's log, {@code <report>-data.jsonl}
     * @return the log of the states at the run's start, {@code <report>-data-start.jsonl}
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Beside the agent's report, from its settings")
    public static File startOf(final File log) {
        return new File(log.getPath().replace(LOG_ENDING, "-start" + LOG_ENDING));
    }

    /**
     * @param state a table's state, {@code <database>/<table>@<ranges>}
     * @return its database, table and ranges
     */
    public static String[] partsOf(final String state) {
        return STATE_PARTS.split(state, -1);
    }

    /**
     * Adds each state to a log, a line each, {@code {"table":"<table>","data":"<state>"}}.
     *
     * @param states each as {@code <database>/<table>@<ranges>}
     * @param log the log, the data's or the one of the states at the run's start
     * @return nothing, for work that returns
     * @throws IOException if the log can't be written
     */
    public static Void logged(final List<String> states, final File log) throws IOException {
        try (OutputStream out = new FileOutputStream(log, true)) {
            for (final String data : states) {
                out.write(("{\"table\":\"" + partsOf(data)[1] + "\",\"data\":\"" + data + "\"}\n")
                        .getBytes(StandardCharsets.UTF_8));
            }
        }
        return null;
    }

    /**
     * Makes the log of the states at the run's start, empty if no table was written to it, so the loop's second
     * start, which waits for it, sees the stand-in is done. If it can't be made, that start waits its longest.
     *
     * @param log the data's log, {@code <report>-data.jsonl}
     * @return whether the log is there
     */
    public static boolean startWritten(final File log) {
        try {
            logged(Collections.<String>emptyList(), startOf(log));
            return true;
        } catch (IOException unwritten) {
            return false;
        }
    }

    /**
     * @param folder the data folder
     * @param logs the logs beside it
     * @return whether nothing of an earlier run is left
     */
    public static boolean cleared(final File folder, final File... logs) {
        try {
            if (folder.isDirectory()) {
                try (Stream<Path> all = Files.walk(folder.toPath())) {
                    for (final Path each : (Iterable<Path>) all.sorted(Comparator.reverseOrder())::iterator) {
                        Files.delete(each);
                    }
                }
            }
            for (final File log : logs) {
                Files.deleteIfExists(log.toPath());
            }
            return true;
        } catch (IOException left) {
            return false;
        }
    }
}
