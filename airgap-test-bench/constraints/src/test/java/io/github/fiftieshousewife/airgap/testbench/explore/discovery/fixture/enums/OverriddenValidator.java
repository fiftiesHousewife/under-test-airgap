package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture.enums;

import java.util.Map;

public final class OverriddenValidator {

    public enum Frequency {
        DAYS,
        WEEKS,
        YEARS {
            @Override
            public boolean isRepayment() {
                return false;
            }
        };

        public boolean isRepayment() {
            return this != WEEKS;
        }
    }

    public void validate(final Map<String, String> body) {
        if (!Frequency.valueOf(body.get("frequency")).isRepayment()) {
            throw new IllegalArgumentException("frequency");
        }
    }
}
