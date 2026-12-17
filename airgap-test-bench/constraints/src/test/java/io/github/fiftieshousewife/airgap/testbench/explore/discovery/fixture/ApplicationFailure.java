package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture;

public abstract class ApplicationFailure extends RuntimeException {

    private static final long serialVersionUID = 1L;

    protected ApplicationFailure(final String message) {
        super(message);
    }
}
