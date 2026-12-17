package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture;

import java.util.Map;

public final class PairedValidator {

    public void validate(final Map<String, Object> body) {
        final TermErrors errors = new TermErrors();
        if (body.containsKey("groupId")) {
            if (body.containsKey("clientId")) {
                errors.parameter("clientId").failWith("cannot.be.passed.with.groupId");
            }
        }
        needed(body, errors);
        if (!errors.getErrors().isEmpty()) {
            throw new TermsInvalid(errors.getErrors());
        }
    }

    private static void needed(final Map<String, Object> body, final TermErrors errors) {
        if (body.containsKey("repaymentEvery") && !body.containsKey("locale")) {
            errors.parameter("locale").failWith("needed.with.repaymentEvery");
        }
    }
}
