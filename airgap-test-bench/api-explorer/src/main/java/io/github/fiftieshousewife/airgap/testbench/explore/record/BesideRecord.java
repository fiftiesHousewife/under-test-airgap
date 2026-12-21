package io.github.fiftieshousewife.airgap.testbench.explore.record;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.StandInDatabase;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.StandInDatabases;
import java.io.File;
import java.io.IOException;
import java.util.List;

/**
 * The files kept beside a run's SQL record, {@code <report>-sql.jsonl}: each is named for the report, with an ending
 * of its own, as {@code <report>-data.jsonl} is.
 */
public final class BesideRecord {

    private static final String RECORD_ENDING = "-sql.jsonl";

    private BesideRecord() {
    }

    /**
     * @param record the SQL record
     * @param ending the other file's ending, such as {@code -data.jsonl}
     * @return that file, in the record's folder
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Beside the SQL record the loop names")
    public static File of(final File record, final String ending) {
        return new File(record.getPath().substring(0, record.getPath().length() - RECORD_ENDING.length()) + ending);
    }

    /**
     * @param record the SQL record
     * @return the databases standing in, from the agent's file of their servers beside the record
     * @throws IOException if that file can't be read
     */
    public static List<StandInDatabase> standIns(final File record) throws IOException {
        return StandInDatabases.listedIn(of(record, "-h2-servers.jsonl"));
    }
}
