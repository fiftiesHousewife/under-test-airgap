package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded;

public class Wrapper {

    final String entity;
    final String json;

    Wrapper(final String entity, final String json) {
        this.entity = entity;
        this.json = json;
    }

    public boolean isUserResource() {
        return "USER".equals(entity);
    }

    public boolean isOwnChange(final String user) {
        return isUserResource() && user.equals(entity);
    }
}
