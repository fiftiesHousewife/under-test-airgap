package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls;

import java.util.Optional;
import java.util.function.IntConsumer;

public class Lambdas {

    public int found(final Optional<Integer> office, final int id) {
        return office.orElseThrow(() -> new IllegalStateException("office.not.found." + id));
    }

    public void each(final int limit, final int amount) {
        final IntConsumer check = value -> {
            if (value > limit) {
                throw new IllegalArgumentException("amount.over.limit");
            }
        };
        check.accept(amount);
    }

    public void passed(final int limit, final int amount) {
        whenSet(amount, value -> {
            if (value > limit) {
                throw new IllegalArgumentException("amount.over.limit");
            }
        });
    }

    public void referred(final Limits limits, final int amount) {
        whenSet(amount, limits::check);
    }

    public static final class Limits {

        private final int most;

        public Limits(final int most) {
            this.most = most;
        }

        void check(final int value) {
            if (value > most) {
                throw new IllegalArgumentException("amount.over.most");
            }
        }
    }

    private static void whenSet(final int value, final IntConsumer check) {
        if (value != 0) {
            check.accept(value);
        }
    }
}
