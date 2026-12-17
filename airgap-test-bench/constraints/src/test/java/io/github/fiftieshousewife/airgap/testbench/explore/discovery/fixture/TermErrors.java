package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class TermErrors {

    private final List<TermError> errors = new ArrayList<>();
    private String named;
    private Object given;

    public TermErrors parameter(final String name) {
        this.named = name;
        return this;
    }

    public TermErrors value(final Object sent) {
        this.given = sent;
        return this;
    }

    public TermErrors notNull() {
        if (this.given == null) {
            errors.add(new TermError(named));
        }
        return this;
    }

    public TermErrors inMinMaxRange(final int min, final int max) {
        if (this.given != null) {
            final int number = (Integer) this.given;
            if (number < min || number > max) {
                errors.add(new TermError(named));
            }
        }
        return this;
    }

    public TermErrors failWith(final String code) {
        errors.add(new TermError(named + "." + code));
        return this;
    }

    public List<TermError> getErrors() {
        return Collections.unmodifiableList(errors);
    }
}
