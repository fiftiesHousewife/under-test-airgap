package io.github.fiftieshousewife.airgap.testbench.explore.record;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;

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
}
