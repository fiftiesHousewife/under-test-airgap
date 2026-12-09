package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.RecordReader.Recorded;
import java.util.List;
import lombok.Builder;
import lombok.Value;

// A statement run with the values bound to it, by position from 1; none if they were withheld
@Value
@Builder
class Ran implements Recorded {

    String sql;
    String thread;
    List<BoundValue> bound;
}
