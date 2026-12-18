package io.github.fiftieshousewife.airgap.testbench.explore.creates.values;

import lombok.Builder;
import lombok.Value;

/** The row a key a create sends belongs to: its table, the key's column and the key, and the statement that made it. */
@Value
@Builder
public class RowOrigin {
    String table;
    String column;
    String key;
    String madeBy;
}
