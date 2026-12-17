package io.github.fiftieshousewife.airgap.testbench.explore.tables;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import lombok.Builder;
import lombok.Value;

/**
 * A read of a join table by one of its keys, as a group's members are read by the group's id: the table, the column
 * compared and the table.column it refers to, the value it was compared with, the table.column each of the table's
 * other keys refers to, by column, and the values the rows held in each other key's column, for a column every row
 * read showed: none if no row was read.
 */
@Value
@Builder
public class JoinRead {

    String table;
    String column;
    String refersTo;
    String value;
    @Builder.Default
    Map<String, String> others = Collections.emptyMap();
    @Builder.Default
    Map<String, Set<String>> held = Collections.emptyMap();
}
