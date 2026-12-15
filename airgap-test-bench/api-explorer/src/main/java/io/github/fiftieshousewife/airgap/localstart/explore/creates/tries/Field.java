package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Value;

/**
 * A field of a create's body, from the API document: its type, its example, if any, the values it allows, if it
 * lists them, the limits its schema puts on its value, and whether it is required.
 */
@Value
@Builder
public class Field {

    String name;
    String type;
    String example;
    @Builder.Default
    List<String> allowed = Collections.emptyList();
    @Builder.Default
    Map<String, String> limits = Collections.emptyMap();
    boolean required;
}
