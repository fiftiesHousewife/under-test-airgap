package io.github.fiftieshousewife.airgap.testbench.explore.rules.kinds;

import java.util.Map;
import java.util.Optional;

// The value a body sends the field a rule is about, where it sends one and the rule holds values to judge it by
final class Sent {

    private Sent() {
    }

    static Optional<String> valueToCheck(final Held rule, final Map<String, String> body) {
        return rule.getValues().isEmpty() ? Optional.empty() : Optional.ofNullable(body.get(rule.getFieldPath()));
    }
}
