package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded;

public class Check {

    private String named;
    private Object given;

    public Check parameter(final String name) {
        this.named = name;
        return this;
    }

    public Check value(final Object v) {
        this.given = v;
        return this;
    }

    public void positive() {
        if (given != null && (Integer) given <= 0) {
            throw new IllegalArgumentException(named + ".not.positive");
        }
    }
}
