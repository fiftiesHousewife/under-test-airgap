package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture;

import java.util.List;
import java.util.Locale;

public final class TermsInvalid extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public TermsInvalid(final List<TermError> errors) {
        super(String.format(Locale.ROOT, "%d invalid", errors.size()));
    }
}
