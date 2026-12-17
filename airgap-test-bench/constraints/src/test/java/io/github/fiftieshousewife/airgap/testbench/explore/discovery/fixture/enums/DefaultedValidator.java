package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture.enums;

import java.util.Map;

public final class DefaultedValidator {

    public enum Frequency {
        DAYS,
        WEEKS;

        public static final Frequency DEFAULT = DAYS;

        public boolean isDefault() {
            return this == DEFAULT;
        }
    }

    public void validate(final Map<String, String> body) {
        if (!Frequency.valueOf(body.get("frequency")).isDefault()) {
            throw new IllegalArgumentException("frequency");
        }
    }
}
