package io.github.fiftieshousewife.airgap.testbench.explore.discovery.fixture;

public final class TermProducts {

    public TermProduct find(final Object id) {
        return new TermProduct(id != null);
    }
}
