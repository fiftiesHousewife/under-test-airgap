package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture;

import java.util.Map;

public final class BuiltValidator {

    public void validate(final Map<String, Object> body) {
        final TermErrors errors = new TermErrors();
        errors.parameter("loanType").value(body.get("loanType")).notNull().inMinMaxRange(1, 4);
        errors.parameter("principal").value(body.get("principal")).notNull();
        if (!errors.getErrors().isEmpty()) {
            throw new IllegalArgumentException("invalid");
        }
    }
}
