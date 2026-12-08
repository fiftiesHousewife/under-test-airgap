package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import lombok.Value;

// A value read from a result, by the column the driver named, table.column when it knew the table
@Value
class ReadValue {

    String column;
    String text;
}
