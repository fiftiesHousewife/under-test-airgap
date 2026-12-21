package io.github.fiftieshousewife.airgap.testbench.explore.catalog;

import lombok.Builder;
import lombok.Value;

/**
 * A column of a stand-in table: its type as the database gives it, with its size and a number's digits after the
 * point, whether it may be NULL, whether it has a default or is an identity, so a row may leave it out, whether a
 * unique index of its own holds it, and whether any unique index holds it, alone or with other columns; and the
 * clause of a CHECK constraint on it alone, or null.
 */
@Value
@Builder(toBuilder = true)
public class Column {

    String name;
    String type;
    int size;
    int scale;
    boolean nullable;
    boolean defaulted;
    boolean identity;
    boolean unique;
    boolean inUniqueKey;
    String check;
}
