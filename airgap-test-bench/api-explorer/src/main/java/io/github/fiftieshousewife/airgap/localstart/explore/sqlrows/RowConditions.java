package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Builder;
import lombok.Value;

/**
 * The conditions a row must meet for a lookup to find it (see {@link LookupConditions}): the column the lookup's
 * value was compared with, the values its other columns are compared with, and, for each column a join compares with
 * another table's, the conditions on that table's row; and the values the column a row is found for must not hold, as
 * other fields of the body sending it hold them, so a lookup by the row's value shows the one field it followed.
 */
@Value
@Builder(toBuilder = true)
public class RowConditions {

    String table;
    String lookedUpBy;
    @Builder.Default
    Map<String, String> own = Collections.emptyMap();
    @Builder.Default
    List<JoinedRow> joined = Collections.emptyList();
    @Builder.Default
    Set<String> avoided = Collections.emptySet();

}
