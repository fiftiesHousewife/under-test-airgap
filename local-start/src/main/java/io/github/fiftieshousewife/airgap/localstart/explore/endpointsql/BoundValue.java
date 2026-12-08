package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import lombok.Value;

// A value bound to a statement's placeholder, by position from 1, as text; null for a NULL
@Value
class BoundValue {

    int position;
    String text;
}
