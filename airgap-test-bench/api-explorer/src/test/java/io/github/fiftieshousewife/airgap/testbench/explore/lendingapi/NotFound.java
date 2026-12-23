package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

// A row the body names isn't there: the lending API answers it with a 404, any other check the body fails with a 400
public final class NotFound extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public NotFound(final String code) {
        super(code);
    }
}
