package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls;

public class Looping {

    static boolean deeper;

    public void create(final String body) {
        if (body.length() == level(1)) {
            throw new IllegalArgumentException("level.matched");
        }
    }

    static int level(final int n) {
        final int out;
        if (deeper && level(n + 1) > n) {
            out = 1;
        } else {
            out = 2;
        }
        return out;
    }
}
