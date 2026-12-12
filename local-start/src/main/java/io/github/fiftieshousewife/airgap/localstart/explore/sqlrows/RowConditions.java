package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Value;

/**
 * The conditions a row must meet for a lookup to find it (see {@link LookupConditions}): the column the lookup's
 * value was compared with, the values its other columns are compared with, and, for each column a join compares with
 * another table's, the conditions on that table's row.
 */
@Value
@Builder
public class RowConditions {

    String table;
    String lookedUpBy;
    @Builder.Default
    Map<String, String> own = Collections.emptyMap();
    @Builder.Default
    List<JoinedRow> joined = Collections.emptyList();

    /**
     * @param value the value the lookup compared with its column
     * @return these conditions with that column equal to the value, so a row made to meet them meets the lookup
     */
    public RowConditions with(final String value) {
        final Map<String, String> keyed = new LinkedHashMap<>(own);
        keyed.put(lookedUpBy, value);
        return RowConditions.builder().table(table).lookedUpBy(lookedUpBy).own(keyed).joined(joined).build();
    }
}
