package io.github.fiftieshousewife.airgap.testbench.explore.record;

import io.github.fiftieshousewife.airgap.testbench.explore.record.RecordReader.Recorded;
import java.util.List;
import lombok.Builder;
import lombok.Value;

/**
 * A result a statement gave: from a query, or the keys an insert generated; the code that ran the statement, empty
 * where the record doesn't say; how many rows were read, whether all were, and the values read, each named
 * table.column as the driver named it
 */
@Value
@Builder
public class Got implements Recorded {

    public static final String GENERATED_KEYS = "getGeneratedKeys";

    String sql;
    String thread;
    String caller;
    String made;
    int rows;
    boolean whole;
    List<ReadValue> values;

    public boolean isGeneratedKeys() {
        return GENERATED_KEYS.equals(made);
    }

    public boolean isEmpty() {
        return rows == 0 && whole;
    }
}
