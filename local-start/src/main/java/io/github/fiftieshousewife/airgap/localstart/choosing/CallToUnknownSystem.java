package io.github.fiftieshousewife.airgap.localstart.choosing;

import java.util.List;
import lombok.Value;

/** A refused call to a system no setting names: its kind, target, and stack innermost first. */
@Value
public class CallToUnknownSystem {
    String kind;
    String target;
    List<String> stack;
}
