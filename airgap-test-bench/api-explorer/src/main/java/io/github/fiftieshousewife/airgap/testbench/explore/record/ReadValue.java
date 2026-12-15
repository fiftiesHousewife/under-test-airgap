package io.github.fiftieshousewife.airgap.testbench.explore.record;

import lombok.Value;

/**
 * A value read from a result, by the column the driver named, table.column when it knew the table
 */
@Value
public class ReadValue {

    String column;
    String text;
}
