package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import lombok.Builder;
import lombok.Value;

/** A field of a create's body, from the API document: its type, its example, if any, and whether it is required. */
@Value
@Builder
public class Field {

    String name;
    String type;
    String example;
    boolean required;
}
