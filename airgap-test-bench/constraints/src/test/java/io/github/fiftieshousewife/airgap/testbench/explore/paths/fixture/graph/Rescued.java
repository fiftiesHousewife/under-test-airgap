package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.graph;

public class Rescued {

    public void create(final String body) {
        try {
            parse(body);
        } catch (IllegalStateException e) {
            throw new IllegalArgumentException("body.unreadable", e);
        }
        if (body.isEmpty()) {
            throw new IllegalArgumentException("body.empty");
        }
    }

    static void parse(final String body) {
        if (body.startsWith("x")) {
            throw new IllegalStateException("x");
        }
    }
}
