package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture;

import java.util.Collections;
import java.util.Map;

public final class MailedValidator {

    public int check(final Map<String, Object> body) {
        final boolean mailed = (Boolean) body.get("mailed");
        if (mailed) {
            throw new TermsInvalid(Collections.singletonList(new TermError("mailed")));
        }
        return 1;
    }

    public int checkFlag(final boolean mailed) {
        if (mailed) {
            throw new TermsInvalid(Collections.singletonList(new TermError("mailed")));
        }
        return 1;
    }

    public int checkCall(final Map<String, Object> body) {
        if (((Boolean) body.get("mailed")).booleanValue()) {
            throw new TermsInvalid(Collections.singletonList(new TermError("mailed")));
        }
        return 1;
    }
}
