package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture.enums;

import java.util.Map;

public final class FrequencyValidator {

    public enum Frequency {
        DAYS,
        WEEKS,
        MONTHS,
        YEARS;

        public boolean isRepaymentFrequency() {
            return this != YEARS;
        }
    }

    public void validate(final Map<String, String> body) {
        final Frequency frequency = Frequency.valueOf(body.get("repaymentFrequencyType"));
        if (!frequency.isRepaymentFrequency()) {
            throw new IllegalArgumentException("repaymentFrequencyType");
        }
    }
}
