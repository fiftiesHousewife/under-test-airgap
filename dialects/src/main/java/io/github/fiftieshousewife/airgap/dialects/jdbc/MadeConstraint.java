package io.github.fiftieshousewife.airgap.dialects.jdbc;

import lombok.Builder;
import lombok.Value;

// A primary key, unique constraint or foreign key on a table, as H2's information_schema lists it: its index is null
// for a constraint with none, and its columns are joined by _
@Value
@Builder
class MadeConstraint {
    String schema;
    String table;
    String name;
    String type;
    String index;
    String columns;
}
