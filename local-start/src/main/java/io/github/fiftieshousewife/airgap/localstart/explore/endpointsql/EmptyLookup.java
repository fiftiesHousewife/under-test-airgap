package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import java.util.List;
import lombok.Value;

// A query that found no row: the table it looked in, the columns it compared, and the parameters whose values it was
// given, none if no parameter's value reached it
@Value
class EmptyLookup {

    String table;
    List<String> columns;
    List<String> fields;
}
