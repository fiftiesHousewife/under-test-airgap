package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import java.util.Map;
import lombok.Value;

/** The rules a create's model held for each field a try sent (see {@link RulesShown}), and their version. */
@Value
public class ShownRules {

    int version;
    Map<String, ?> fields;
}
