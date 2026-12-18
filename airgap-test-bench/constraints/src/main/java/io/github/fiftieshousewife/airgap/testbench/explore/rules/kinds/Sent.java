package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import java.util.Optional;

// The value a body sends the field a rule is about, where it sends one and the rule holds values to judge it by
final class Sent {

    private Sent() {
    }

    static Optional<String> valueToCheck(final Held rule, final RequestValues values) {
        return rule.getValues().isEmpty() ? Optional.empty() : values.valueOf(rule.getFieldPath());
    }
}
