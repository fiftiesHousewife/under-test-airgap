package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

public class Checked {

    public void validate(final String name, final int age) {
        if (name == null) {
            throw new IllegalArgumentException("name");
        }
        if (age < 18) {
            throw new IllegalStateException("age");
        }
    }

    public void nested(final int amount, final boolean large) {
        if (large) {
            if (amount < 1000) {
                throw new IllegalStateException("amount");
            }
        }
    }

    public void chosen(final int kind) {
        switch (kind) {
            case 1, 2 -> throw new IllegalStateException("kind");
            default -> {
                return;
            }
        }
    }

    public boolean linked(final boolean exists, final boolean flag) {
        final boolean linked = exists && flag;
        return linked;
    }
}
