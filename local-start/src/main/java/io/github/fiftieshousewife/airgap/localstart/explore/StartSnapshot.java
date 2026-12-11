package io.github.fiftieshousewife.airgap.localstart.explore;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.starting.Exerciser;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

/**
 * What the loop's second start runs once the application is ready, in place of the explorer: it makes the data folder
 * afresh, as the explorer does, so the stand-in keeps every table as it is then, and waits until the stand-in has
 * written each table's state, its log there and growing no more for a second, or for a minute at most. The stand-in
 * makes the log, empty, when it had no table to write.
 */
public final class StartSnapshot implements Exerciser {

    private static final long PAUSE_MILLIS = 250;
    private static final int STILL_PAUSES = 4;
    private static final int MOST_PAUSES = 240;

    private final File record;

    /** @param record the start's SQL record, beside which the stand-in writes the data */
    public StartSnapshot(final File record) {
        this.record = record;
    }

    @Override
    public void run() throws IOException, InterruptedException {
        TableStates.fromNow(record);
        final File log = startLogOf(record);
        long size = -2;
        int still = 0;
        for (int pause = 0; pause < MOST_PAUSES && still < STILL_PAUSES; pause++) {
            Thread.sleep(PAUSE_MILLIS);
            final long now = sizeOf(log);
            still = now >= 0 && now == size ? still + 1 : 0;
            size = now;
        }
    }

    // The log's size, or -1 while it isn't there
    private static long sizeOf(final File log) throws IOException {
        return log.isFile() ? Files.size(log.toPath()) : -1;
    }

    /**
     * @param record a start's SQL record, {@code <report>-sql.jsonl}
     * @return the log of each table's state as the data folder was made, {@code <report>-data-start.jsonl}
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Beside the SQL record the loop names")
    public static File startLogOf(final File record) {
        return new File(TableStates.stemOf(record) + "-data-start.jsonl");
    }
}
