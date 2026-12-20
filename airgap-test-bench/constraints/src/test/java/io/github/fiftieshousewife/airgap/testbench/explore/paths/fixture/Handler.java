package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

public class Handler {

    public void create(final int amount, final int term) {
        if (term > 0) {
            Validator.amount(amount * 2);
        }
    }

    public void checked(final Rule rule, final int value) {
        rule.check(value);
    }

    public void limited(final int amount) {
        if (amount > Limits.most()) {
            throw new IllegalArgumentException("amount.above.limit");
        }
    }

    public static final class Limits {

        private Limits() {
        }

        public static int most() {
            return 500;
        }
    }

    public interface Rule {
        void check(int value);
    }

    public static final class Positive implements Rule {

        @Override
        public void check(final int value) {
            if (value <= 0) {
                throw new IllegalStateException("not.positive");
            }
        }
    }

    public static final class Validator {

        private Validator() {
        }

        public static void amount(final int doubled) {
            if (doubled > 1000) {
                throw new IllegalArgumentException("amount.too.large");
            }
        }
    }
}
