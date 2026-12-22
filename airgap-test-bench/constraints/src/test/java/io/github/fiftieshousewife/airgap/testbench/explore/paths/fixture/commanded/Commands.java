package io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded;

public class Commands {

    private final ProductValidator validator = new ProductValidator();

    public void process(final Wrapper wrapper) {
        withRetry(new Context(wrapper, Command.from(wrapper.json, wrapper.entity)));
    }

    private void withRetry(final Context context) {
        ThreadLocal.withInitial(() -> attempt(context)).get();
    }

    private boolean attempt(final Context context) {
        validator.validate(context.command().json());
        return true;
    }

    private static final class Context {

        private final Wrapper wrapperHeld;
        private final Command commandHeld;

        private Context(final Wrapper wrapper, final Command command) {
            this.wrapperHeld = wrapper;
            this.commandHeld = command;
        }

        Wrapper wrapper() {
            return wrapperHeld;
        }

        Command command() {
            return commandHeld;
        }
    }
}
