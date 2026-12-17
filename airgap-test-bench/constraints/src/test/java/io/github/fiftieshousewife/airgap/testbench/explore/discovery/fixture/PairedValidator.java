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

    @SuppressWarnings("PMD.CyclomaticComplexity") // a null check under a test that the field is sent is the shape read
    public void guarded(final Map<String, Object> body) {
        if (body.containsKey("groupId")) {
            if (body.get("groupId") == null) {
                throw new IllegalArgumentException("groupId");
            }
        }
        if (body.get("name") == null) {
            throw new IllegalArgumentException("name");
        }
    }

    @SuppressWarnings("PMD.CyclomaticComplexity") // two null checks that fail together are the shape read
    public void either(final Map<String, Object> body) {
        if (body.get("clientId") == null && body.get("staffId") == null) {
            throw new IllegalArgumentException("Either clientId or staffId must be provided");
        }
        if (body.get("message") == null) {
            throw new IllegalArgumentException("message");
        }
    }
}
