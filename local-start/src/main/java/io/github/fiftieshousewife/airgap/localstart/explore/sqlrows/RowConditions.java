package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Value;

/**
 * The conditions a row must meet for a lookup to find it (see {@link LookupConditions}): the values its own columns
 * are compared with, and, for each column a join compares with another table's, the conditions on that table's row.
 */
@Value
@Builder
public class RowConditions {

    String table;
    @Builder.Default
    Map<String, String> own = Collections.emptyMap();
    @Builder.Default
    List<JoinedRow> joined = Collections.emptyList();
}
