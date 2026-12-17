package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Map;
import java.util.Objects;

@SuppressFBWarnings(value = "IMPROPER_UNICODE", justification = "Compared as an application's validator does")
public final class RepeatedValidator {

    public void repeated(final Map<String, String> body) {
        if (!body.get("repeatPassword").equals(body.get("password"))) {
            throw new IllegalArgumentException("repeatPassword");
        }
    }

    public void matched(final Map<String, Object> body) {
        if (!Objects.equals(body.get("confirmedEmail"), body.get("email"))) {
            throw new IllegalArgumentException("confirmedEmail");
        }
    }

    public void sameCount(final Map<String, Integer> body) {
        if (body.get("installments").intValue() != body.get("repayments").intValue()) {
            throw new IllegalArgumentException("installments");
        }
    }

    public void constant(final Map<String, String> body) {
        if (!"ACTIVE".equals(body.get("status"))) {
            throw new IllegalArgumentException("status");
        }
    }

    public void different(final Map<String, String> body) {
        if (body.get("toAccountId").equals(body.get("fromAccountId"))) {
            throw new IllegalArgumentException("toAccountId");
        }
    }

    public void anyCase(final Map<String, String> body) {
        if (!body.get("confirmedCode").equalsIgnoreCase(body.get("code"))) {
            throw new IllegalArgumentException("confirmedCode");
        }
    }

    public void grouped(final Map<String, Object> body) {
        if (body.get("groupId") != null) {
            if (!body.get("groupName").equals(body.get("name"))) {
                throw new IllegalArgumentException("groupName");
            }
        }
    }
}
