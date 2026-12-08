package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import lombok.Value;

// A parameter of an endpoint mapped to the column its value reached, and the rule that matched it
@Value
class ParameterColumn {

    String field;
    Column column;
    String rule;
}
