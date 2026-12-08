package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import lombok.Value;

// An id a response gave its own resource: the resource's name for it, such as clientId, and its value
@Value
class AnsweredId {

    String name;
    String value;
}
