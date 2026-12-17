package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture.paths;

import java.util.Map;

public final class FloatingService {

    private final FloatingValidator validator;

    public FloatingService(final FloatingValidator validator) {
        this.validator = validator;
    }

    public void submit(final Map<String, Object> body) {
        validator.validate(body);
    }
}
