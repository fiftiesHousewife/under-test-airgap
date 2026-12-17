package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture.enums;

import java.util.Locale;
import java.util.Map;

public final class UpperValidator {

    public enum Frequency {
        DAYS,
        YEARS;

        public boolean isRepayment() {
            return this != YEARS;
        }
    }

    public void validate(final Map<String, String> body) {
        if (!Frequency.valueOf(body.get("frequency").toUpperCase(Locale.ROOT)).isRepayment()) {
            throw new IllegalArgumentException("frequency");
        }
    }
}
