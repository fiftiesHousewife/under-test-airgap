package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded;

public class Commands {

    private final ProductValidator validator = new ProductValidator();

    public void process(final Wrapper wrapper) {
        validator.validate(Command.from(wrapper.json, wrapper.entity).json());
    }
}
