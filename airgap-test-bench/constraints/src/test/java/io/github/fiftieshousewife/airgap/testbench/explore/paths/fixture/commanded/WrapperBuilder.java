package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded;

public class WrapperBuilder {

    private String entity;
    private String json;

    public WrapperBuilder named(final String name) {
        this.entity = name;
        return this;
    }

    public WrapperBuilder forProduct() {
        this.entity = "PRODUCT";
        return this;
    }

    public WrapperBuilder withJson(final String text) {
        this.json = text;
        return this;
    }

    public Wrapper build() {
        return new Wrapper(entity, json);
    }
}
