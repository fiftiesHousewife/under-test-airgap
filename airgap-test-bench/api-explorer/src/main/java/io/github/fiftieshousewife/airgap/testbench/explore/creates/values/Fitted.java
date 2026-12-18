package io.github.fiftieshousewife.airgap.testbench.explore.creates.values;

import lombok.Value;

/** A value fitted to its field's rules, with how it was fitted. */
@Value(staticConstructor = "of")
public class Fitted {
    String text;
    Fit fit;
}
