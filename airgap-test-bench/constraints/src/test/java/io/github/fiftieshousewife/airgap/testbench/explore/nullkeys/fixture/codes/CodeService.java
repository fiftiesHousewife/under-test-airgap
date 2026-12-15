package io.github.fiftieshousewife.airgap.testbench.explore.nullkeys.fixture.codes;

public interface CodeService {

    boolean requested(String deliveryMethodName);

    boolean validated(String otpToken);
}
