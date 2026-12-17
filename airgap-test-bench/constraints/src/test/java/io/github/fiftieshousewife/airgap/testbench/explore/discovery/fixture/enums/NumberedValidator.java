package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture.enums;

import java.util.Map;

public final class NumberedValidator {

    public enum Status {
        OPEN,
        CLOSED;

        public static Status valueOf(final Integer code) {
            return values()[code];
        }

        public boolean isOpen() {
            return this == OPEN;
        }
    }

    public void validate(final Map<String, Integer> body) {
        if (!Status.valueOf(body.get("status")).isOpen()) {
            throw new IllegalArgumentException("status");
        }
    }
}
