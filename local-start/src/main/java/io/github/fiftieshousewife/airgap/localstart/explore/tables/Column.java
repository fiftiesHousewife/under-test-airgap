package io.github.fiftieshousewife.airgap.localstart.explore.tables;

import lombok.Builder;
import lombok.Value;

/**
 * A column of a stand-in table: its type as the database gives it, whether it may be NULL, whether it has a default
 * or is an identity, so a row may leave it out, and whether a unique index of its own holds it.
 */
@Value
@Builder
public class Column {

    String name;
    String type;
    int size;
    boolean nullable;
    boolean defaulted;
    boolean identity;
    boolean unique;
}
