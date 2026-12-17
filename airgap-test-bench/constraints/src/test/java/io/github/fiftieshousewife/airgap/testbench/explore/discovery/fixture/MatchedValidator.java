package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture;

import java.util.Map;

public final class MatchedValidator {

    public void validate(final Map<String, String> body) {
        matching(body.get("repeatPin"), body.get("pin"));
    }

    private static void matching(final String value, final String other) {
        if (!value.equals(other)) {
            throw new IllegalArgumentException("mismatch");
        }
    }
}
