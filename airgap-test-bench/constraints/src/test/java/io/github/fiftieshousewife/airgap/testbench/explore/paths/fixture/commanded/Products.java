package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded;

public class Products {

    private final Commands commands = new Commands();

    public void create(final String text) {
        commands.process(new WrapperBuilder().named("PRODUCT").withJson(text).build());
    }
}
