package io.github.fiftieshousewife.airgap.localstart.choosing;

import java.util.List;
import lombok.Value;

/**
 * A refused call to a system the settings don't list: its kind, target, stack innermost first, the setting that held its
 * address (null if the report names none), and whether the start was ready without it.
 */
@Value
public class CallToUnknownSystem {
    String kind;
    String target;
    List<String> stack;
    String setting;
    boolean readyWithout;
}
