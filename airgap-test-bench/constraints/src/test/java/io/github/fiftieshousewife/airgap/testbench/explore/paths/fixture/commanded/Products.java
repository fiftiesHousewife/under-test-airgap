package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded;

public class Products {

    private final Commands commands = new Commands();

    public void create(final String text) {
        commands.process(new WrapperBuilder().named("PRODUCT").withJson(text).build());
    }

    public void submit(final String text) {
        final Wrapper wrapper = new WrapperBuilder().forProduct().withJson(text).build();
        if (wrapper.isOwnChange(System.getProperty("user.name"))) {
            throw new IllegalStateException("own.user");
        }
        commands.process(wrapper);
    }
}
