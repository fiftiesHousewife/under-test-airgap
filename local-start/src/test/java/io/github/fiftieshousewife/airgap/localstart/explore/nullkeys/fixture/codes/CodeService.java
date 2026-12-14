package io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.fixture.codes;

public interface CodeService {

    boolean requested(String deliveryMethodName);

    boolean validated(String otpToken);
}
