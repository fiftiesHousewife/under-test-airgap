package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture.enums;

import java.util.Map;

public final class CodedValidator {

    public enum Status {
        OPEN,
        CLOSED;

        public static Status valueOf(final int code) {
            return values()[code];
        }

        public boolean isOpen() {
            return this == OPEN;
        }
    }

    public void validate(final Map<String, String> body) {
        if (!Status.valueOf(Integer.parseInt(body.get("status"))).isOpen()) {
            throw new IllegalArgumentException("status");
        }
    }
}
