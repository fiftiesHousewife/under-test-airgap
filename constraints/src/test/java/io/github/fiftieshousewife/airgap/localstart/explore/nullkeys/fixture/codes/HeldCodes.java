package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.codes;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

// A service comparing the values it is passed: one with a constant, the other with a code it made and holds
@SuppressFBWarnings(value = "IMPROPER_UNICODE", justification = "A fixture comparing as an application compares")
public final class HeldCodes implements CodeService {

    private String made = "";

    @Override
    public boolean requested(final String deliveryMethodName) {
        if (!"email".equalsIgnoreCase(deliveryMethodName)) {
            throw new IllegalArgumentException("Invalid delivery method");
        }
        made = "X7K2Q";
        return true;
    }

    @Override
    public boolean validated(final String otpToken) {
        if (!made.equalsIgnoreCase(otpToken)) {
            throw new IllegalArgumentException("Invalid OTP token");
        }
        return true;
    }
}
