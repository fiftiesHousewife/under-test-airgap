package io.github.fiftieshousewife.airgap.dialects.recorded;

import java.util.List;
import lombok.Builder;
import lombok.Value;

/**
 * A statement a stand-in ran for the application: its SQL as the application sent it, the method that ran it, the
 * values bound to its placeholders, and the rows it changed, or -1 where the method gave no count.
 */
@Value
@Builder
public class Execution {

    String sql;
    String how;
    List<BoundValue> values;
    long updated;
}
