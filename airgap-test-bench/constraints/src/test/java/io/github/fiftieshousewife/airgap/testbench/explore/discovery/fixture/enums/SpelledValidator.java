package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture.enums;

import java.util.Locale;
import java.util.Map;

public final class SpelledValidator {

    public enum Status {
        OPEN,
        CLOSED;

        public static Status fromName(final CharSequence name) {
            return valueOf(name.toString().toUpperCase(Locale.ROOT));
        }

        public boolean isOpen() {
            return this == OPEN;
        }
    }

    public void validate(final Map<String, String> body) {
        if (!Status.fromName(body.get("status")).isOpen()) {
            throw new IllegalArgumentException("status");
        }
    }
}
