package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.calls;

public class Overloaded {

    public String create(final String body) {
        return create(body, false);
    }

    public String create(final String body, final boolean dryRun) {
        return dryRun ? "" : body;
    }
}
