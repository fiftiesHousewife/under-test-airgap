package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import java.util.Map;
import lombok.Builder;
import lombok.Value;

/**
 * A column of a lookup's row that a join compares with another table's column, and the conditions the lookup put on
 * that table's row: a lookup of a code's values joins the codes on {@code code_id}, where {@code code_name} is
 * {@code Gender}.
 */
@Value
@Builder
public class JoinedRow {

    String column;
    String table;
    String refersTo;
    Map<String, String> conditions;
}
