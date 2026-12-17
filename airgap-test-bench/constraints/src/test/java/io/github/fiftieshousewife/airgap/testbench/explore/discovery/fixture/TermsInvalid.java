package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture;

import java.util.ArrayList;
import java.util.List;

public final class TermsInvalid extends RuntimeException {

    private static final long serialVersionUID = 1L;
    private final transient List<TermError> errors;

    public TermsInvalid(final List<TermError> errors) {
        super("invalid");
        this.errors = new ArrayList<>(errors);
    }

    public int count() {
        return errors.size();
    }
}
