package io.github.fiftieshousewife.airgap.testbench.explore.catalog;

import lombok.Builder;
import lombok.Value;

/**
 * A foreign key of the stand-in's schema: a table's column, the table and column it refers to, and whether it may be
 * NULL.
 */
@Value
@Builder
public class ForeignKey {

    String table;
    String column;
    String refersTo;
    String referredColumn;
    boolean nullable;

    @Override
    public String toString() {
        return table + "." + column + " -> " + refersTo;
    }
}
