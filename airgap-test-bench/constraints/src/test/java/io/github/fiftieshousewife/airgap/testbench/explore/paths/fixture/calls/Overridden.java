package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

public class Overridden {

    private final Account account;

    public Overridden(final Account account) {
        this.account = account;
    }

    public void create(final String body) {
        account.check(body);
        Account.audit(body);
    }

    public static class Account {

        public void check(final String body) {
            if (body.isEmpty()) {
                throw new IllegalArgumentException("account.empty");
            }
        }

        public static void audit(final String body) {
            if (body.length() > 100) {
                throw new IllegalArgumentException("audit.long");
            }
        }
    }

    public static class Savings extends Account {

        @Override
        public void check(final String body) {
            if (body.startsWith("x")) {
                throw new IllegalArgumentException("savings.x");
            }
        }

        @SuppressFBWarnings(value = "HSM_HIDING_METHOD",
                justification = "A static method hiding its superclass's, which a static call never runs")
        public static void audit(final String body) {
            if (body.endsWith("y")) {
                throw new IllegalArgumentException("savings.audit");
            }
        }
    }
}
