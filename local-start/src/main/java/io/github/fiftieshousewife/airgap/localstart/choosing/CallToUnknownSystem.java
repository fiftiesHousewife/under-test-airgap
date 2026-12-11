package io.github.fiftieshousewife.airgap.localstart.choosing;

import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Value;

/**
 * A refused call to a system the settings don't list: its kind, target, stack innermost first, the setting that held
 * its address (null if the report names none), and whether the start was ready without it.
 */
@Value
public class CallToUnknownSystem {
    @Getter(AccessLevel.PACKAGE) String kind;
    String target;
    @Getter(AccessLevel.PACKAGE) List<String> stack;
    @Getter(AccessLevel.PACKAGE) String setting;
    @Getter(AccessLevel.PACKAGE) boolean readyWithout;
}
