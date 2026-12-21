package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture;

public class ManyWays {

    public void create(final String body) {
        check(3, body);
    }

    @SuppressWarnings("PMD.CyclomaticComplexity")
    static void check(final int kind, final String body) {
        if (kind == 1 || kind == 2 || kind == 3) {
            if (body.isEmpty()) {
                throw new IllegalArgumentException("body.empty");
            }
        }
    }
}
