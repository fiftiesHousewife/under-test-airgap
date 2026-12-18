package io.github.fiftieshousewife.airgap.testbench.explore.sqlrows;

import java.util.Map;
import lombok.Value;

/** The rules a create's model held for each field a try sent (see RulesShown), and the version they came from. */
@Value
public class ShownRules {

    int version;
    Map<String, ?> fields;
}
