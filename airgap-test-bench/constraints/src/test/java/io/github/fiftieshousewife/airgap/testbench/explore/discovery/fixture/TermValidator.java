package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture;

import java.util.ArrayList;
import java.util.List;

public final class TermValidator {

    public void validate(final int type) {
        if (type < 1 || type > 4) {
            throw new IllegalArgumentException("type");
        }
    }

    public void named(final int type, final String name) {
        if (type > 0) {
            if (name == null) {
                throw new IllegalStateException("name");
            }
        }
    }

    public List<TermError> gathered(final Integer term) {
        final List<TermError> errors = new ArrayList<>();
        if (term == null) {
            errors.add(new TermError("term"));
        }
        return errors;
    }
}
