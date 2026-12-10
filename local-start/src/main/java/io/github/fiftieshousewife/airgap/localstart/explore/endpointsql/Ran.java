package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.RecordReader.Recorded;
import java.util.List;
import lombok.Builder;
import lombok.Value;

// A statement run with the values bound to it, by position from 1, none if they were withheld; and the rows an update,
// insert or delete changed, null where the record holds no count
@Value
@Builder
class Ran implements Recorded {

    String sql;
    String thread;
    List<BoundValue> bound;
    Integer updated;

    // Whether it may have changed rows: a count above 0, or no count
    boolean isChanging() {
        return updated == null || updated > 0;
    }
}
