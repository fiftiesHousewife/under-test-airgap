package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.RecordReader.Recorded;
import java.util.List;
import lombok.Builder;
import lombok.Value;

// A result a statement gave: from a query, or the keys an insert generated; how many rows were read, whether all
// were, and the values read, each named table.column as the driver named it
@Value
@Builder
class Got implements Recorded {

    public static final String GENERATED_KEYS = "getGeneratedKeys";

    String sql;
    String thread;
    String made;
    int rows;
    boolean whole;
    List<ReadValue> values;

    boolean isGeneratedKeys() {
        return GENERATED_KEYS.equals(made);
    }

    boolean isEmpty() {
        return rows == 0 && whole;
    }
}
