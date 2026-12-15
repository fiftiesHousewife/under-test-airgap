package io.github.fiftieshousewife.airgap.localstart.explore.servererrors;

import java.util.Collection;
import java.util.Map;
import lombok.Value;

// The request a server error responded to: the fields its route takes, and the values it was sent
@Value
class Sending {

    Collection<String> fields;
    Map<String, String> sent;
}
